package com.alireza.vdlpro.ui.components

import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.alireza.vdlpro.data.AppStrings
import com.alireza.vdlpro.data.AppTab
import com.alireza.vdlpro.ui.theme.LatinSerifFontFamily
import com.alireza.vdlpro.ui.theme.LocalSoftPalette

fun openTelegramHandle(context: Context, handleWithoutAt: String) {
    val clean = handleWithoutAt.removePrefix("@").trim()
    val tgIntent = Intent(Intent.ACTION_VIEW, Uri.parse("tg://resolve?domain=$clean"))
    val webIntent = Intent(Intent.ACTION_VIEW, Uri.parse("https://t.me/$clean"))
    try {
        context.startActivity(tgIntent)
    } catch (_: Exception) {
        runCatching { context.startActivity(webIntent) }
    }
}

@Composable
fun SoftCard(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit
) {
    val palette = LocalSoftPalette.current
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = palette.cardBg,
        border = BorderStroke(1.dp, palette.borderHairline),
        shadowElevation = 0.dp
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            content = content
        )
    }
}

@Composable
fun SoftTopBar(
    strings: AppStrings,
    statusText: String,
    statusColor: Color,
    selectedTab: AppTab,
    onSelectTab: (AppTab) -> Unit,
    onOpenAbout: () -> Unit
) {
    val palette = LocalSoftPalette.current

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // Row 1: App Title (no logo, no tagline) + Status Pill + About Us
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "All Video Downloader",
                    fontFamily = LatinSerifFontFamily,
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    maxLines = 1,
                    overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    color = palette.textPrimary,
                    modifier = Modifier.weight(1f, fill = false).padding(end = 8.dp)
                )

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Status Pill
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = palette.cardBg,
                        border = BorderStroke(1.dp, palette.borderHairline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(8.dp)
                                    .clip(CircleShape)
                                    .background(statusColor)
                            )
                            Text(
                                text = statusText,
                                style = MaterialTheme.typography.labelMedium,
                                color = palette.textMuted
                            )
                        }
                    }

                    // About Us button
                    OutlinedButton(
                        onClick = onOpenAbout,
                        shape = RoundedCornerShape(10.dp),
                        border = BorderStroke(1.dp, palette.accentGold),
                        colors = ButtonDefaults.outlinedButtonColors(
                            containerColor = palette.cardBg,
                            contentColor = palette.textPrimary,
                            disabledContainerColor = palette.disabledBg,
                            disabledContentColor = palette.disabledContent
                        ),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Text(
                            text = strings.aboutUs,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
        }

        // Row 2: 3-Tab Pill Switcher
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(14.dp),
            color = palette.pillContainerBg,
            border = BorderStroke(1.dp, palette.borderHairline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(4.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                val tabs = listOf(
                    AppTab.DOWNLOAD to strings.tabDownload,
                    AppTab.HISTORY to strings.tabHistory,
                    AppTab.SETTINGS to strings.tabSettings
                )
                tabs.forEach { (tab, label) ->
                    val isSelected = tab == selectedTab
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isSelected) palette.cardBg else Color.Transparent)
                            .then(
                                if (isSelected) {
                                    Modifier.border(1.dp, palette.accentGold, RoundedCornerShape(10.dp))
                                } else {
                                    Modifier
                                }
                            )
                            .clickable { onSelectTab(tab) }
                            .padding(vertical = 9.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isSelected) palette.textPrimary else palette.textMuted,
                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SoftPrimaryButton(
    text: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalSoftPalette.current
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(12.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = palette.accentGold,
            contentColor = Color(0xFF101B2B),
            disabledContainerColor = palette.disabledBg,
            disabledContentColor = palette.disabledContent
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
fun SoftSecondaryButton(
    text: String,
    enabled: Boolean = true,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalSoftPalette.current
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.height(46.dp),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, if (enabled) palette.borderStrong else palette.borderHairline),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = palette.inputBg,
            contentColor = palette.textPrimary,
            disabledContainerColor = palette.disabledBg,
            disabledContentColor = palette.disabledContent
        )
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge
        )
    }
}

@Composable
fun SoftFooter() {
    val palette = LocalSoftPalette.current
    val context = LocalContext.current

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 12.dp, horizontal = 16.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "@Alirezazxi",
                fontFamily = LatinSerifFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = palette.accentGold,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { openTelegramHandle(context, "Alirezazxi") }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Text(
                text = "   |   ",
                fontFamily = LatinSerifFontFamily,
                fontSize = 13.sp,
                color = palette.textMuted
            )
            Text(
                text = "@CivilUMA",
                fontFamily = LatinSerifFontFamily,
                fontWeight = FontWeight.SemiBold,
                fontSize = 13.sp,
                color = palette.accentGold,
                textDecoration = TextDecoration.Underline,
                modifier = Modifier
                    .clip(RoundedCornerShape(6.dp))
                    .clickable { openTelegramHandle(context, "CivilUMA") }
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
    }
}
