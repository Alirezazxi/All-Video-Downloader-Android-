package com.alireza.vdlpro.data

import android.content.Context
import android.media.MediaScannerConnection
import android.os.Environment
import com.yausername.ffmpeg.FFmpeg
import com.yausername.youtubedl_android.YoutubeDL
import com.yausername.youtubedl_android.YoutubeDLRequest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.net.URL
import java.util.Locale
import java.util.regex.Pattern

object VideoLinkService {

    @Volatile
    private var initialized = false

    suspend fun ensureInitialized(context: Context): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            if (!initialized) {
                synchronized(this) {
                    if (!initialized) {
                        YoutubeDL.getInstance().init(context.applicationContext)
                        FFmpeg.getInstance().init(context.applicationContext)
                        initialized = true
                    }
                }
            }
        }
    }

    suspend fun getInstalledYtDlpVersion(context: Context): String = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized(context).getOrThrow()
            val req = YoutubeDLRequest(emptyList()).apply {
                addOption("--version")
            }
            val resp = YoutubeDL.getInstance().execute(req, null, null)
            resp.out.trim().lineSequence().firstOrNull()?.ifBlank { null } ?: "yt-dlp"
        }.getOrElse { "yt-dlp (bundled)" }
    }

    suspend fun analyzeUrl(context: Context, rawUrl: String): Result<AnalyzedVideo> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized(context).getOrThrow()
            val trimmed = rawUrl.trim()
            val host = runCatching { URL(trimmed).host }.getOrNull() ?: "web"

            val info = YoutubeDL.getInstance().getInfo(trimmed)
            val title = info.title?.trim().takeUnless { it.isNullOrBlank() } ?: "Video - $host"
            val formats = info.formats.orEmpty()

            // Collect real available video heights from yt-dlp formats
            val bestAudioSize = formats
                .filter { it.vcodec == "none" && it.acodec != "none" }
                .maxOfOrNull { it.fileSize.takeIf { s -> s > 0 } ?: it.fileSizeApproximate } ?: 0L

            val heightMap = linkedMapOf<Int, Long>()
            for (f in formats) {
                val h = f.height
                if (h > 0 && f.vcodec != "none") {
                    val vSize = f.fileSize.takeIf { s -> s > 0 } ?: f.fileSizeApproximate
                    val estTotal = if (vSize > 0) {
                        if (f.acodec == "none" && bestAudioSize > 0) vSize + bestAudioSize else vSize
                    } else 0L
                    val prev = heightMap[h] ?: 0L
                    if (estTotal > prev || !heightMap.containsKey(h)) {
                        heightMap[h] = estTotal
                    }
                }
            }

            val sortedHeights = heightMap.keys.sortedDescending()
            val qualityOptions = mutableListOf<VideoQualityOption>()

            for (h in sortedHeights) {
                val sizeBytes = heightMap[h] ?: 0L
                val sizeStr = if (sizeBytes > 0L) {
                    String.format(Locale.US, " • %.1f MB", sizeBytes / (1024.0 * 1024.0))
                } else ""

                val tierPrefix = when {
                    h >= 4320 -> "8K "
                    h >= 2160 -> "4K "
                    h >= 1440 -> "2K "
                    else -> ""
                }
                val label = "${tierPrefix}${h}p"
                qualityOptions.add(
                    VideoQualityOption(
                        id = "${h}p",
                        labelFa = "کیفیت - $label$sizeStr",
                        labelEn = "Quality - $label$sizeStr",
                        formatSelector = "bestvideo[height<=$h]+bestaudio/best[height<=$h]/best",
                        isAudioOnly = false,
                        extension = "mp4",
                        sizeHint = sizeStr
                    )
                )
            }

            if (qualityOptions.isEmpty()) {
                qualityOptions.add(
                    VideoQualityOption(
                        id = "best",
                        labelFa = "بهترین کیفیت موجود",
                        labelEn = "Best Available Quality",
                        formatSelector = "bestvideo+bestaudio/best",
                        isAudioOnly = false,
                        extension = "mp4"
                    )
                )
            }

            qualityOptions.add(
                VideoQualityOption(
                    id = "audio",
                    labelFa = "فقط صدا - MP3",
                    labelEn = "Audio Only - MP3",
                    formatSelector = "bestaudio/best",
                    isAudioOnly = true,
                    extension = "mp3"
                )
            )

            AnalyzedVideo(
                sourceUrl = trimmed,
                title = title,
                sourceHost = info.extractorKey ?: host,
                qualities = qualityOptions
            )
        }
    }

    private val speedRegex = Pattern.compile("""at\s+([^\s]+/s)""")
    private val etaRegex = Pattern.compile("""ETA\s+([^\s]+)""")

    fun parseSpeedFromLine(line: String): String {
        val m = speedRegex.matcher(line)
        return if (m.find()) m.group(1) ?: "" else ""
    }

    fun parseEtaFromLine(line: String): String {
        val m = etaRegex.matcher(line)
        return if (m.find()) m.group(1) ?: "" else ""
    }

    fun getOutputDirectory(): File {
        @Suppress("DEPRECATION")
        val dir = File(
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
            "All Video Downloader"
        )
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    suspend fun startOrResumeDownload(
        context: Context,
        processId: String,
        url: String,
        option: VideoQualityOption,
        onProgress: (percent: Int, speed: String, eta: String) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized(context).getOrThrow()
            val outDir = getOutputDirectory()

            val request = YoutubeDLRequest(url).apply {
                addOption("--continue")
                addOption("--no-mtime")
                addOption("-o", "${outDir.absolutePath}/%(title).60s_${option.id}.%(ext)s")
                if (option.isAudioOnly) {
                    addOption("-x")
                    addOption("--audio-format", "mp3")
                    addOption("--audio-quality", "0")
                } else {
                    addOption("-f", option.formatSelector)
                    addOption("--merge-output-format", "mp4")
                }
            }

            YoutubeDL.getInstance().execute(request, processId) { progress, etaInSeconds, line ->
                val pct = progress.toInt().coerceIn(0, 100)
                val speed = parseSpeedFromLine(line)
                val eta = parseEtaFromLine(line).ifBlank {
                    if (etaInSeconds > 0) "${etaInSeconds}s" else ""
                }
                onProgress(pct, speed, eta)
            }

            // Refresh media gallery/downloads index
            val files = outDir.listFiles()?.map { it.absolutePath }?.toTypedArray()
            if (!files.isNullOrEmpty()) {
                MediaScannerConnection.scanFile(context, files, null, null)
            }
        }
    }

    fun pauseOrCancelProcess(processId: String): Boolean {
        return runCatching {
            YoutubeDL.getInstance().destroyProcessById(processId)
        }.getOrDefault(false)
    }

    data class EngineUpdateResult(
        val updated: Boolean,
        val statusText: String,
        val version: String
    )

    suspend fun updateYtDlpEngine(context: Context): Result<EngineUpdateResult> = withContext(Dispatchers.IO) {
        runCatching {
            ensureInitialized(context).getOrThrow()
            val status = YoutubeDL.getInstance().updateYoutubeDL(
                context.applicationContext,
                YoutubeDL.UpdateChannel._STABLE
            )
            val newVersion = getInstalledYtDlpVersion(context)
            EngineUpdateResult(
                updated = (status == YoutubeDL.UpdateStatus.DONE),
                statusText = status?.name ?: "DONE",
                version = newVersion
            )
        }
    }
}
