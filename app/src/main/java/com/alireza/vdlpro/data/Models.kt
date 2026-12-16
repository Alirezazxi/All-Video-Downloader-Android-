package com.alireza.vdlpro.data

enum class AppLanguage(val code: String) {
    FA("fa"),
    EN("en")
}

enum class AppTab {
    DOWNLOAD,
    HISTORY,
    SETTINGS
}

data class VideoQualityOption(
    val id: String,
    val labelFa: String,
    val labelEn: String,
    val extension: String,
    val downloadUrl: String,
    val sizeHint: String = ""
)

data class AnalyzedVideo(
    val sourceUrl: String,
    val title: String,
    val sourceHost: String,
    val qualities: List<VideoQualityOption>
)

data class HistoryEntry(
    val id: String,
    val title: String,
    val sourceUrl: String,
    val qualityLabel: String,
    val timestampText: String,
    val status: String
)

data class DownloadProgressState(
    val isAnalyzing: Boolean = false,
    val isDownloading: Boolean = false,
    val isPaused: Boolean = false,
    val progressFraction: Float = 0f,
    val progressPercent: Int = 0,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val speedBytesPerSec: Long = 0L,
    val statusMessage: String = "",
    val isError: Boolean = false,
    val isSuccess: Boolean = false
)
