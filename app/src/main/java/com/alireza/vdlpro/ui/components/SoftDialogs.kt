package com.alireza.vdlpro.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.alireza.vdlpro.data.AppStrings
import com.alireza.vdlpro.ui.theme.LatinSerifFontFamily
import com.alireza.vdlpro.ui.theme.LocalSoftPalette

@Composable
fun AboutUsDialog(
    strings: AppStrings,
    onDismiss: () -> Unit
) {
    val palette = LocalSoftPalette.current
    val context = LocalContext.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 520.dp),
            shape = RoundedCornerShape(18.dp),
            color = palette.cardBg,
            border = BorderStroke(1.dp, palette.borderHairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = strings.aboutUs,
                        style = MaterialTheme.typography.titleMedium,
                        color = palette.textPrimary
                    )
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = palette.inputBg,
                        border = BorderStroke(1.dp, palette.borderHairline)
                    ) {
                        Text(
                            text = "All Video Downloader",
                            fontFamily = LatinSerifFontFamily,
                            fontWeight = FontWeight.Bold,
                            fontSize = 12.sp,
                            color = palette.accentGold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                HorizontalDivider(color = palette.borderHairline)
                Spacer(modifier = Modifier.height(14.dp))

                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState())
                            .fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Line 1: Designer
                        Text(
                            text = "Designer : Alireza Abbaszadeh",
                            fontFamily = LatinSerifFontFamily,
                            fontWeight = FontWeight.Medium,
                            fontSize = 15.sp,
                            color = palette.textPrimary
                        )

                        // Line 2: Telegram ID (clickable)
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Telegram ID : ",
                                fontFamily = LatinSerifFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "@Alirezazxi",
                                fontFamily = LatinSerifFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = palette.accentGold,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { openTelegramHandle(context, "Alirezazxi") }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }

                        // Line 3: Telegram Group (clickable)
                        Row(
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Telegram Group : ",
                                fontFamily = LatinSerifFontFamily,
                                fontWeight = FontWeight.Medium,
                                fontSize = 15.sp,
                                color = palette.textPrimary
                            )
                            Text(
                                text = "@CivilUMA",
                                fontFamily = LatinSerifFontFamily,
                                fontWeight = FontWeight.Bold,
                                fontSize = 15.sp,
                                color = palette.accentGold,
                                textDecoration = TextDecoration.Underline,
                                modifier = Modifier
                                    .clip(RoundedCornerShape(6.dp))
                                    .clickable { openTelegramHandle(context, "CivilUMA") }
                                    .padding(horizontal = 4.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(18.dp))

                SoftPrimaryButton(
                    text = strings.closeBtn,
                    modifier = Modifier.fillMaxWidth(),
                    onClick = onDismiss
                )
            }
        }
    }
}

@Composable
fun SoftConfirmDialog(
    title: String,
    message: String,
    confirmText: String,
    cancelText: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val palette = LocalSoftPalette.current

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(max = 460.dp),
            shape = RoundedCornerShape(18.dp),
            color = palette.cardBg,
            border = BorderStroke(1.dp, palette.borderHairline)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(10.dp))
                Column(
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
                ) {
                    Text(
                        text = message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = palette.textMuted
                    )
                }
                Spacer(modifier = Modifier.height(18.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    SoftSecondaryButton(
                        text = cancelText,
                        modifier = Modifier.weight(1f),
                        onClick = onDismiss
                    )
                    SoftPrimaryButton(
                        text = confirmText,
                        modifier = Modifier.weight(1f),
                        onClick = onConfirm
                    )
                }
            }
        }
    }
}
