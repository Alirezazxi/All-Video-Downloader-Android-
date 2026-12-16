package com.alireza.vdlpro

import android.app.DownloadManager
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentCopy
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.alireza.vdlpro.data.*
import com.alireza.vdlpro.ui.components.*
import com.alireza.vdlpro.ui.theme.LocalSoftPalette
import com.alireza.vdlpro.ui.theme.VdlProTheme
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val storage = StorageService(applicationContext)

        setContent {
            var isDark by remember { mutableStateOf(storage.isDarkTheme()) }
            var language by remember { mutableStateOf(storage.getLanguage()) }
            var fontScale by remember { mutableStateOf(storage.getFontScale()) }
            var defaultQuality by remember { mutableStateOf(storage.getDefaultQuality()) }
            var engineVersion by remember { mutableStateOf(storage.getEngineVersion()) }
            var engineLastCheck by remember { mutableStateOf(storage.getEngineLastCheck()) }
            var history by remember { mutableStateOf(storage.getHistory()) }

            LaunchedEffect(Unit) {
                val ver = VideoLinkService.getInstalledYtDlpVersion(applicationContext)
                engineVersion = "yt-dlp $ver + FFmpeg"
                storage.setEngineVersion(engineVersion)
            }

            val strings = Localization.of(language)
            val layoutDir = if (language == AppLanguage.FA) LayoutDirection.Rtl else LayoutDirection.Ltr

            VdlProTheme(
                darkTheme = isDark,
                fontScale = fontScale,
                isPersian = (language == AppLanguage.FA)
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides layoutDir) {
                    VdlProApp(
                        strings = strings,
                        language = language,
                        isDark = isDark,
                        fontScale = fontScale,
                        defaultQuality = defaultQuality,
                        engineVersion = engineVersion,
                        engineLastCheck = engineLastCheck,
                        history = history,
                        onToggleTheme = { dark ->
                            isDark = dark
                            storage.setDarkTheme(dark)
                        },
                        onChangeLanguage = { lang ->
                            language = lang
                            storage.setLanguage(lang)
                        },
                        onChangeFontScale = { scale ->
                            val clamped = scale.coerceIn(0.85f, 1.30f)
                            fontScale = clamped
                            storage.setFontScale(clamped)
                        },
                        onChangeDefaultQuality = { q ->
                            defaultQuality = q
                            storage.setDefaultQuality(q)
                        },
                        onEngineUpdated = { newVer, checkTime ->
                            engineVersion = newVer
                            engineLastCheck = checkTime
                            storage.setEngineVersion(newVer)
                            storage.setEngineLastCheck(checkTime)
                        },
                        onAddHistory = { entry ->
                            val updated = listOf(entry) + history
                            history = updated
                            storage.saveHistory(updated)
                        },
                        onDeleteHistory = { id ->
                            val updated = history.filterNot { it.id == id }
                            history = updated
                            storage.saveHistory(updated)
                        },
                        onClearHistory = {
                            history = emptyList()
                            storage.saveHistory(emptyList())
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VdlProApp(
    strings: AppStrings,
    language: AppLanguage,
    isDark: Boolean,
    fontScale: Float,
    defaultQuality: String,
    engineVersion: String,
    engineLastCheck: String,
    history: List<HistoryEntry>,
    onToggleTheme: (Boolean) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    onChangeDefaultQuality: (String) -> Unit,
    onEngineUpdated: (String, String) -> Unit,
    onAddHistory: (HistoryEntry) -> Unit,
    onDeleteHistory: (String) -> Unit,
    onClearHistory: () -> Unit
) {
    val palette = LocalSoftPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var selectedTab by remember { mutableStateOf(AppTab.DOWNLOAD) }
    var showAboutDialog by remember { mutableStateOf(false) }

    var urlInput by remember { mutableStateOf("") }
    var analyzedVideo by remember { mutableStateOf<AnalyzedVideo?>(null) }
    var selectedQuality by remember { mutableStateOf<VideoQualityOption?>(null) }
    var progressState by remember { mutableStateOf(DownloadProgressState()) }

    var activeProcessId by remember { mutableStateOf("vdl_main_task") }
    var userPaused by remember { mutableStateOf(false) }
    var userCancelled by remember { mutableStateOf(false) }

    fun launchDownload(video: AnalyzedVideo, quality: VideoQualityOption) {
        userPaused = false
        userCancelled = false
        val pid = "vdl_${System.currentTimeMillis()}"
        activeProcessId = pid

        scope.launch {
            progressState = progressState.copy(
                isDownloading = true,
                isPaused = false,
                isError = false,
                isSuccess = false,
                statusMessage = ""
            )
            val res = VideoLinkService.startOrResumeDownload(
                context = context,
                processId = pid,
                url = video.sourceUrl,
                option = quality,
                onProgress = { pct, speed, eta ->
                    progressState = progressState.copy(
                        isDownloading = true,
                        isPaused = false,
                        progressFraction = (pct / 100f).coerceIn(0f, 1f),
                        progressPercent = pct,
                        speedText = speed,
                        etaText = eta
                    )
                }
            )
            res.onSuccess {
                val label = if (language == AppLanguage.FA) quality.labelFa else quality.labelEn
                val dateStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                onAddHistory(
                    HistoryEntry(
                        id = System.currentTimeMillis().toString(),
                        title = video.title,
                        sourceUrl = video.sourceUrl,
                        qualityLabel = label,
                        timestampText = dateStr,
                        status = strings.statusDone
                    )
                )
                progressState = DownloadProgressState(
                    isSuccess = true,
                    progressFraction = 1f,
                    progressPercent = 100,
                    statusMessage = strings.downloadCompletedMsg
                )
            }.onFailure { err ->
                when {
                    userPaused -> {
                        progressState = progressState.copy(
                            isDownloading = false,
                            isPaused = true,
                            speedText = ""
                        )
                    }
                    userCancelled -> {
                        progressState = DownloadProgressState(
                            statusMessage = strings.downloadCancelledMsg
                        )
                    }
                    else -> {
                        progressState = progressState.copy(
                            isDownloading = false,
                            isPaused = false,
                            isError = true,
                            speedText = "",
                            statusMessage = err.localizedMessage ?: strings.statusError
                        )
                    }
                }
            }
        }
    }

    val statusText = when {
        progressState.isAnalyzing -> strings.statusAnalyzing
        progressState.isPaused -> strings.statusPaused
        progressState.isDownloading -> strings.statusDownloading
        progressState.isError -> strings.statusError
        progressState.isSuccess -> strings.statusDone
        else -> strings.statusReady
    }
    val statusColor = when {
        progressState.isError -> palette.error
        progressState.isPaused -> palette.warning
        progressState.isAnalyzing || progressState.isDownloading -> palette.warning
        else -> palette.success
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = palette.canvasBg,
        bottomBar = {
            Surface(
                color = palette.canvasBg,
                modifier = Modifier.navigationBarsPadding()
            ) {
                SoftFooter()
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .statusBarsPadding()
        ) {
            SoftTopBar(
                strings = strings,
                statusText = statusText,
                statusColor = statusColor,
                selectedTab = selectedTab,
                onSelectTab = { selectedTab = it },
                onOpenAbout = { showAboutDialog = true }
            )

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                when (selectedTab) {
                    AppTab.DOWNLOAD -> DownloadWorkspace(
                        strings = strings,
                        language = language,
                        urlInput = urlInput,
                        onUrlChange = { urlInput = it },
                        analyzedVideo = analyzedVideo,
                        selectedQuality = selectedQuality,
                        onSelectQuality = { selectedQuality = it },
                        progressState = progressState,
                        onAnalyze = {
                            val trimmed = urlInput.trim()
                            if (!trimmed.startsWith("http://") && !trimmed.startsWith("https://")) {
                                progressState = DownloadProgressState(
                                    statusMessage = strings.invalidUrlMsg,
                                    isError = true
                                )
                                return@DownloadWorkspace
                            }
                            scope.launch {
                                progressState = DownloadProgressState(isAnalyzing = true)
                                val result = VideoLinkService.analyzeUrl(context, trimmed)
                                result.onSuccess { video ->
                                    analyzedVideo = video
                                    selectedQuality = video.qualities.firstOrNull { it.id == defaultQuality }
                                        ?: video.qualities.firstOrNull()
                                    progressState = DownloadProgressState()
                                }.onFailure { err ->
                                    progressState = DownloadProgressState(
                                        statusMessage = err.localizedMessage ?: strings.invalidUrlMsg,
                                        isError = true
                                    )
                                }
                            }
                        },
                        onStartDownload = {
                            val video = analyzedVideo ?: return@DownloadWorkspace
                            val quality = selectedQuality ?: return@DownloadWorkspace
                            launchDownload(video, quality)
                        },
                        onPauseDownload = {
                            userPaused = true
                            VideoLinkService.pauseOrCancelProcess(activeProcessId)
                        },
                        onResumeDownload = {
                            val video = analyzedVideo ?: return@DownloadWorkspace
                            val quality = selectedQuality ?: return@DownloadWorkspace
                            launchDownload(video, quality)
                        },
                        onCancelDownload = {
                            userCancelled = true
                            VideoLinkService.pauseOrCancelProcess(activeProcessId)
                            if (progressState.isPaused) {
                                progressState = DownloadProgressState(statusMessage = strings.downloadCancelledMsg)
                            }
                        },
                        onOpenDownloads = {
                            runCatching {
                                context.startActivity(Intent(DownloadManager.ACTION_VIEW_DOWNLOADS))
                            }
                        }
                    )

                    AppTab.HISTORY -> HistoryTab(
                        strings = strings,
                        history = history,
                        onDelete = onDeleteHistory,
                        onClearAll = onClearHistory
                    )

                    AppTab.SETTINGS -> SettingsTab(
                        strings = strings,
                        isDark = isDark,
                        language = language,
                        fontScale = fontScale,
                        defaultQuality = defaultQuality,
                        engineVersion = engineVersion,
                        engineLastCheck = engineLastCheck,
                        onToggleTheme = onToggleTheme,
                        onChangeLanguage = onChangeLanguage,
                        onChangeFontScale = onChangeFontScale,
                        onChangeDefaultQuality = onChangeDefaultQuality,
                        onEngineUpdated = onEngineUpdated
                    )
                }
            }
        }
    }

    if (showAboutDialog) {
        AboutUsDialog(
            strings = strings,
            onDismiss = { showAboutDialog = false }
        )
    }
}

@Composable
private fun DownloadWorkspace(
    strings: AppStrings,
    language: AppLanguage,
    urlInput: String,
    onUrlChange: (String) -> Unit,
    analyzedVideo: AnalyzedVideo?,
    selectedQuality: VideoQualityOption?,
    onSelectQuality: (VideoQualityOption) -> Unit,
    progressState: DownloadProgressState,
    onAnalyze: () -> Unit,
    onStartDownload: () -> Unit,
    onPauseDownload: () -> Unit,
    onResumeDownload: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenDownloads: () -> Unit
) {
    val palette = LocalSoftPalette.current
    val clipboard = LocalClipboardManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SoftCard {
            Text(
                text = strings.linkCardTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))

            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = onUrlChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = {
                        Text(
                            text = strings.linkPlaceholder,
                            style = MaterialTheme.typography.bodyMedium,
                            color = palette.textMuted
                        )
                    },
                    shape = RoundedCornerShape(12.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = palette.inputBg,
                        unfocusedContainerColor = palette.inputBg,
                        disabledContainerColor = palette.disabledBg,
                        focusedTextColor = palette.textPrimary,
                        unfocusedTextColor = palette.textPrimary,
                        disabledTextColor = palette.disabledContent,
                        focusedBorderColor = palette.accentGold,
                        unfocusedBorderColor = palette.borderHairline,
                        cursorColor = palette.accentGold
                    )
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SoftSecondaryButton(
                    text = strings.pasteBtn,
                    enabled = !progressState.isDownloading,
                    modifier = Modifier.weight(1f),
                    onClick = {
                        clipboard.getText()?.text?.let { onUrlChange(it) }
                    }
                )
                SoftSecondaryButton(
                    text = strings.clearBtn,
                    enabled = urlInput.isNotEmpty() && !progressState.isDownloading,
                    modifier = Modifier.weight(1f),
                    onClick = { onUrlChange("") }
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            SoftPrimaryButton(
                text = if (progressState.isAnalyzing) strings.statusAnalyzing else strings.analyzeBtn,
                enabled = urlInput.isNotBlank() && !progressState.isAnalyzing && !progressState.isDownloading,
                modifier = Modifier.fillMaxWidth(),
                onClick = onAnalyze
            )
        }

        if (analyzedVideo != null) {
            SoftCard {
                Text(
                    text = strings.qualityCardTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    text = "${strings.videoTitleLabel}: ${analyzedVideo.title}",
                    style = MaterialTheme.typography.bodyLarge,
                    color = palette.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${strings.sourceLabel}: ${analyzedVideo.sourceHost}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )

                Spacer(modifier = Modifier.height(14.dp))
                Text(
                    text = strings.selectQualityHint,
                    style = MaterialTheme.typography.labelLarge,
                    color = palette.textMuted
                )
                Spacer(modifier = Modifier.height(8.dp))

                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    analyzedVideo.qualities.forEach { option ->
                        val isSelected = selectedQuality?.id == option.id
                        val label = if (language == AppLanguage.FA) option.labelFa else option.labelEn
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .clickable(enabled = !progressState.isDownloading && !progressState.isPaused) {
                                    onSelectQuality(option)
                                },
                            shape = RoundedCornerShape(12.dp),
                            color = if (isSelected) palette.accentGold.copy(alpha = 0.16f) else palette.inputBg,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) palette.accentGold else palette.borderHairline
                            )
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 11.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                    color = palette.textPrimary
                                )
                                Text(
                                    text = option.extension.uppercase(),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (isSelected) palette.accentGold else palette.textMuted
                                )
                            }
                        }
                    }
                }

                if (progressState.isDownloading || progressState.isPaused || progressState.isSuccess) {
                    Spacer(modifier = Modifier.height(16.dp))
                    Surface(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        color = palette.inputBg,
                        border = BorderStroke(1.dp, palette.borderHairline)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = "${progressState.progressPercent}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = palette.accentGold
                                )
                                val speedDisplay = progressState.speedText.ifBlank { "--" }
                                Text(
                                    text = "${strings.speedLabel}: $speedDisplay",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textPrimary
                                )
                            }

                            LinearProgressIndicator(
                                progress = { progressState.progressFraction },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(50)),
                                color = palette.accentGold,
                                trackColor = palette.borderHairline
                            )

                            if (progressState.etaText.isNotBlank()) {
                                Text(
                                    text = "ETA: ${progressState.etaText}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.textMuted
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(16.dp))

                when {
                    progressState.isDownloading -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SoftPrimaryButton(
                                text = strings.pauseBtn,
                                modifier = Modifier.weight(1f),
                                onClick = onPauseDownload
                            )
                            SoftSecondaryButton(
                                text = strings.cancelBtn,
                                modifier = Modifier.weight(1f),
                                onClick = onCancelDownload
                            )
                        }
                    }
                    progressState.isPaused -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SoftPrimaryButton(
                                text = strings.resumeBtn,
                                modifier = Modifier.weight(1f),
                                onClick = onResumeDownload
                            )
                            SoftSecondaryButton(
                                text = strings.cancelBtn,
                                modifier = Modifier.weight(1f),
                                onClick = onCancelDownload
                            )
                        }
                    }
                    else -> {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            SoftPrimaryButton(
                                text = strings.downloadBtn,
                                enabled = selectedQuality != null,
                                modifier = Modifier.weight(1.4f),
                                onClick = onStartDownload
                            )
                            SoftSecondaryButton(
                                text = strings.openDownloadsBtn,
                                modifier = Modifier.weight(1f),
                                onClick = onOpenDownloads
                            )
                        }
                    }
                }
            }
        }

        if (progressState.statusMessage.isNotBlank()) {
            SoftCard {
                Text(
                    text = progressState.statusMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (progressState.isError) palette.error else palette.success
                )
            }
        }
    }
}

@Composable
private fun HistoryTab(
    strings: AppStrings,
    history: List<HistoryEntry>,
    onDelete: (String) -> Unit,
    onClearAll: () -> Unit
) {
    val palette = LocalSoftPalette.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    var showClearConfirm by remember { mutableStateOf(false) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (history.isEmpty()) {
            SoftCard {
                Text(
                    text = strings.historyEmptyTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = palette.textPrimary
                )
                Spacer(modifier = Modifier.height(6.dp))
                Text(
                    text = strings.historyEmptySubtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
            }
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                SoftSecondaryButton(
                    text = strings.clearHistoryBtn,
                    onClick = { showClearConfirm = true }
                )
            }

            history.forEach { item ->
                SoftCard {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Top
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = item.title,
                                style = MaterialTheme.typography.titleMedium,
                                color = palette.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "${item.qualityLabel} • ${item.timestampText}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = palette.textMuted
                            )
                        }
                        Row {
                            IconButton(onClick = {
                                clipboard.setText(AnnotatedString(item.sourceUrl))
                                Toast.makeText(context, strings.copiedMsg, Toast.LENGTH_SHORT).show()
                            }) {
                                Icon(
                                    imageVector = Icons.Outlined.ContentCopy,
                                    contentDescription = strings.copyLink,
                                    tint = palette.accentGold
                                )
                            }
                            IconButton(onClick = { onDelete(item.id) }) {
                                Icon(
                                    imageVector = Icons.Outlined.DeleteOutline,
                                    contentDescription = strings.deleteItem,
                                    tint = palette.error
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearConfirm) {
        SoftConfirmDialog(
            title = strings.clearHistoryConfirmTitle,
            message = strings.clearHistoryConfirmBody,
            confirmText = strings.confirmBtn,
            cancelText = strings.cancelBtn,
            onConfirm = {
                onClearAll()
                showClearConfirm = false
            },
            onDismiss = { showClearConfirm = false }
        )
    }
}

@Composable
private fun SettingsTab(
    strings: AppStrings,
    isDark: Boolean,
    language: AppLanguage,
    fontScale: Float,
    defaultQuality: String,
    engineVersion: String,
    engineLastCheck: String,
    onToggleTheme: (Boolean) -> Unit,
    onChangeLanguage: (AppLanguage) -> Unit,
    onChangeFontScale: (Float) -> Unit,
    onChangeDefaultQuality: (String) -> Unit,
    onEngineUpdated: (String, String) -> Unit
) {
    val palette = LocalSoftPalette.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var isCheckingEngine by remember { mutableStateOf(false) }
    var engineStatusMsg by remember { mutableStateOf("") }
    var isUpdatingApp by remember { mutableStateOf(false) }
    var appUpdateProgress by remember { mutableStateOf<Int?>(null) }
    var appUpdateStatusMsg by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        SoftCard {
            Text(
                text = strings.settingsAppearanceTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(14.dp))

            Text(
                text = strings.themeLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SegmentedOption(
                    text = strings.themeDay,
                    selected = !isDark,
                    modifier = Modifier.weight(1f),
                    onClick = { onToggleTheme(false) }
                )
                SegmentedOption(
                    text = strings.themeNight,
                    selected = isDark,
                    modifier = Modifier.weight(1f),
                    onClick = { onToggleTheme(true) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = strings.languageLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                SegmentedOption(
                    text = strings.langFa,
                    selected = language == AppLanguage.FA,
                    modifier = Modifier.weight(1f),
                    onClick = { onChangeLanguage(AppLanguage.FA) }
                )
                SegmentedOption(
                    text = strings.langEn,
                    selected = language == AppLanguage.EN,
                    modifier = Modifier.weight(1f),
                    onClick = { onChangeLanguage(AppLanguage.EN) }
                )
            }

            Spacer(modifier = Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = strings.fontSizeLabel,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.textMuted
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    SoftSecondaryButton(
                        text = "A-",
                        enabled = fontScale > 0.86f,
                        onClick = { onChangeFontScale(fontScale - 0.05f) }
                    )
                    Text(
                        text = "${(fontScale * 100).toInt()}%",
                        style = MaterialTheme.typography.labelLarge,
                        color = palette.textPrimary
                    )
                    SoftSecondaryButton(
                        text = "A+",
                        enabled = fontScale < 1.29f,
                        onClick = { onChangeFontScale(fontScale + 0.05f) }
                    )
                }
            }
        }

        SoftCard {
            Text(
                text = strings.defaultQualityLabel,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(10.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf("4320p" to "8K", "2160p" to "4K", "1080p" to "1080p", "720p" to "720p", "audio" to "MP3")
                    .forEach { (id, label) ->
                        SegmentedOption(
                            text = label,
                            selected = defaultQuality == id,
                            modifier = Modifier.weight(1f),
                            onClick = { onChangeDefaultQuality(id) }
                        )
                    }
            }
        }

        SoftCard {
            Text(
                text = strings.appUpdateCardTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${strings.appVersionLabel}: v${AppUpdateService.currentVersionName()}",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = strings.appTrustedSourceLabel,
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )

            appUpdateProgress?.let { pct ->
                Spacer(modifier = Modifier.height(10.dp))
                LinearProgressIndicator(
                    progress = { (pct / 100f).coerceIn(0f, 1f) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(8.dp)
                        .clip(RoundedCornerShape(4.dp)),
                    color = palette.accentGold,
                    trackColor = palette.inputBg
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "${strings.downloadingAppUpdateMsg}: $pct%",
                    style = MaterialTheme.typography.labelMedium,
                    color = palette.textMuted
                )
            }

            if (appUpdateStatusMsg.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = appUpdateStatusMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.accentGold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            SoftPrimaryButton(
                text = if (isUpdatingApp) {
                    appUpdateProgress?.let { "${strings.downloadingAppUpdateMsg} ($it%)" } ?: strings.checkingAppUpdateMsg
                } else {
                    strings.appUpdateBtn
                },
                enabled = !isUpdatingApp,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        isUpdatingApp = true
                        appUpdateProgress = null
                        appUpdateStatusMsg = ""
                        val checkRes = AppUpdateService.checkLatestRelease()
                        checkRes.onSuccess { info ->
                            if (!info.hasUpdate || info.apkDownloadUrl == null) {
                                appUpdateStatusMsg = "${strings.appUpToDateMsg} (v${info.currentVersion})"
                            } else {
                                appUpdateProgress = 0
                                val dlRes = AppUpdateService.downloadAndInstallUpdate(
                                    context = context,
                                    apkUrl = info.apkDownloadUrl,
                                    onProgress = { pct -> appUpdateProgress = pct }
                                )
                                dlRes.onSuccess { outcome ->
                                    appUpdateStatusMsg = when (outcome) {
                                        AppInstallOutcome.INSTALLER_OPENED -> strings.appUpdateInstallerOpenedMsg
                                        AppInstallOutcome.PERMISSION_REQUIRED -> strings.appUpdatePermissionMsg
                                    }
                                }.onFailure { err ->
                                    appUpdateStatusMsg = err.localizedMessage ?: strings.statusError
                                }
                            }
                        }.onFailure { err ->
                            appUpdateStatusMsg = err.localizedMessage ?: strings.statusError
                        }
                        appUpdateProgress = null
                        isUpdatingApp = false
                    }
                }
            )
        }

        SoftCard {
            Text(
                text = strings.engineCardTitle,
                style = MaterialTheme.typography.titleMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "${strings.engineVersionLabel}: $engineVersion",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textPrimary
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "${strings.engineLastCheckLabel}: $engineLastCheck",
                style = MaterialTheme.typography.bodyMedium,
                color = palette.textMuted
            )

            if (engineStatusMsg.isNotBlank()) {
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = engineStatusMsg,
                    style = MaterialTheme.typography.bodyMedium,
                    color = palette.accentGold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))
            SoftPrimaryButton(
                text = if (isCheckingEngine) strings.checkingEngineMsg else strings.checkEngineUpdateBtn,
                enabled = !isCheckingEngine,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    scope.launch {
                        isCheckingEngine = true
                        engineStatusMsg = ""
                        val res = VideoLinkService.updateYtDlpEngine(context)
                        val nowStr = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US).format(Date())
                        res.onSuccess { info ->
                            onEngineUpdated("yt-dlp ${info.version} + FFmpeg", nowStr)
                            engineStatusMsg = if (info.updated) strings.engineUpdatedMsg else strings.engineUpToDateMsg
                        }.onFailure { err ->
                            onEngineUpdated(engineVersion, nowStr)
                            engineStatusMsg = err.localizedMessage ?: strings.statusError
                        }
                        isCheckingEngine = false
                    }
                }
            )
        }
    }
}

@Composable
private fun SegmentedOption(
    text: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    val palette = LocalSoftPalette.current
    Box(
        modifier = modifier
            .clip(RoundedCornerShape(12.dp))
            .background(if (selected) palette.accentGold.copy(alpha = 0.18f) else palette.inputBg)
            .border(
                1.dp,
                if (selected) palette.accentGold else palette.borderHairline,
                RoundedCornerShape(12.dp)
            )
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) palette.textPrimary else palette.textMuted,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
        )
    }
}
