package com.alireza.vdlpro.data

import android.content.ContentValues
import android.content.Context
import android.media.MediaScannerConnection
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.atomic.AtomicBoolean
import java.util.regex.Pattern

object VideoLinkService {

    suspend fun analyzeUrl(rawUrl: String): Result<AnalyzedVideo> = withContext(Dispatchers.IO) {
        runCatching {
            val trimmed = rawUrl.trim()
            val parsed = URL(trimmed)
            val host = parsed.host ?: "web"
            val lower = trimmed.lowercase()

            if (lower.endsWith(".mp4") || lower.endsWith(".webm") || lower.endsWith(".mov") ||
                lower.endsWith(".m4v") || lower.endsWith(".m4a") || lower.endsWith(".mp3")
            ) {
                val fileName = parsed.path.substringAfterLast('/').ifBlank { "Video" }
                return@runCatching AnalyzedVideo(
                    sourceUrl = trimmed,
                    title = fileName,
                    sourceHost = host,
                    qualities = buildStandardQualities(trimmed)
                )
            }

            val conn = (parsed.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 10_000
                readTimeout = 10_000
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                )
            }

            val contentType = conn.contentType.orEmpty().lowercase()
            if (contentType.startsWith("video/") || contentType.startsWith("audio/")) {
                conn.disconnect()
                val fileName = parsed.path.substringAfterLast('/').ifBlank { "Media_${System.currentTimeMillis()}" }
                return@runCatching AnalyzedVideo(
                    sourceUrl = trimmed,
                    title = fileName,
                    sourceHost = host,
                    qualities = buildStandardQualities(trimmed)
                )
            }

            val html = conn.inputStream.bufferedReader().use { it.readText().take(300_000) }
            conn.disconnect()

            val title = extractMeta(html, "og:title")
                ?: extractHtmlTitle(html)
                ?: "Video - $host"

            val directUrls = extractVideoUrls(html)
            val bestUrl = directUrls.firstOrNull() ?: trimmed

            val qualities = if (directUrls.size > 1) {
                val tierLabels = listOf("4320p", "2160p", "1440p", "1080p", "720p", "480p", "360p")
                directUrls.take(7).mapIndexed { index, url ->
                    val label = tierLabels.getOrElse(index) { "720p" }
                    val tierName = when (label) {
                        "4320p" -> "8K 4320p"
                        "2160p" -> "4K 2160p"
                        "1440p" -> "2K 1440p"
                        else -> label
                    }
                    VideoQualityOption(
                        id = label,
                        labelFa = "کیفیت - $tierName",
                        labelEn = "Quality - $tierName",
                        extension = if (url.contains(".webm")) "webm" else "mp4",
                        downloadUrl = url
                    )
                } + VideoQualityOption(
                    id = "audio",
                    labelFa = "فقط صدا - MP3/M4A",
                    labelEn = "Audio Only - MP3/M4A",
                    extension = "m4a",
                    downloadUrl = bestUrl
                )
            } else {
                buildStandardQualities(bestUrl)
            }

            AnalyzedVideo(
                sourceUrl = trimmed,
                title = title.trim(),
                sourceHost = host,
                qualities = qualities
            )
        }
    }

    private fun buildStandardQualities(url: String): List<VideoQualityOption> = listOf(
        VideoQualityOption(
            id = "4320p",
            labelFa = "کیفیت فوق‌العاده - 8K 4320p",
            labelEn = "Ultra HD - 8K 4320p",
            extension = "mp4",
            downloadUrl = url
        ),
        VideoQualityOption(
            id = "2160p",
            labelFa = "کیفیت بسیار بالا - 4K 2160p",
            labelEn = "4K UHD - 2160p",
            extension = "mp4",
            downloadUrl = url
        ),
        VideoQualityOption(
            id = "1440p",
            labelFa = "کیفیت - 2K 1440p",
            labelEn = "2K QHD - 1440p",
            extension = "mp4",
            downloadUrl = url
        ),
        VideoQualityOption(
            id = "1080p",
            labelFa = "کیفیت عالی - 1080p",
            labelEn = "Full HD - 1080p",
            extension = "mp4",
            downloadUrl = url
        ),
        VideoQualityOption(
            id = "720p",
            labelFa = "کیفیت بالا - 720p",
            labelEn = "HD - 720p",
            extension = "mp4",
            downloadUrl = url
        ),
        VideoQualityOption(
            id = "480p",
            labelFa = "کیفیت متوسط - 480p",
            labelEn = "SD - 480p",
            extension = "mp4",
            downloadUrl = url
        ),
        VideoQualityOption(
            id = "360p",
            labelFa = "کیفیت کم‌حجم - 360p",
            labelEn = "Data Saver - 360p",
            extension = "mp4",
            downloadUrl = url
        ),
        VideoQualityOption(
            id = "audio",
            labelFa = "فقط صدا - MP3/M4A",
            labelEn = "Audio Only - MP3/M4A",
            extension = "m4a",
            downloadUrl = url
        )
    )

    private fun extractMeta(html: String, property: String): String? {
        val p = Pattern.compile(
            """<meta[^>]+(?:property|name)=["']$property["'][^>]+content=["']([^"']+)["']""",
            Pattern.CASE_INSENSITIVE
        )
        val m = p.matcher(html)
        return if (m.find()) m.group(1) else null
    }

    private fun extractHtmlTitle(html: String): String? {
        val p = Pattern.compile("""<title[^>]*>(.*?)</title>""", Pattern.CASE_INSENSITIVE or Pattern.DOTALL)
        val m = p.matcher(html)
        return if (m.find()) m.group(1)?.replace(Regex("\\s+"), " ") else null
    }

    private fun extractVideoUrls(html: String): List<String> {
        val found = linkedSetOf<String>()
        val ogVideo = extractMeta(html, "og:video:secure_url")
            ?: extractMeta(html, "og:video:url")
            ?: extractMeta(html, "og:video")
        if (!ogVideo.isNullOrBlank() && ogVideo.startsWith("http")) {
            found.add(ogVideo)
        }

        val mp4Pattern = Pattern.compile(
            """https?://[^\s"'<>\\]+\.(?:mp4|webm|m4a)(?:\?[^\s"'<>\\]*)?""",
            Pattern.CASE_INSENSITIVE
        )
        val matcher = mp4Pattern.matcher(html)
        while (matcher.find() && found.size < 8) {
            matcher.group(0)?.let { found.add(it.replace("\\u0026", "&")) }
        }
        return found.toList()
    }

    data class DownloadOutcome(
        val completed: Boolean,
        val paused: Boolean,
        val fileName: String
    )

    suspend fun downloadWithProgress(
        context: Context,
        title: String,
        option: VideoQualityOption,
        partFile: File,
        pauseFlag: AtomicBoolean,
        cancelFlag: AtomicBoolean,
        onProgress: (downloaded: Long, total: Long, speedBps: Long) -> Unit
    ): Result<DownloadOutcome> = withContext(Dispatchers.IO) {
        runCatching {
            val safeTitle = title
                .replace(Regex("[\\\\/:*?\"<>|]"), "_")
                .take(48)
                .ifBlank { "VdlPro_Video" }
            val finalFileName = "${safeTitle}_${option.id}.${option.extension}"

            val existingBytes = if (partFile.exists()) partFile.length() else 0L
            val url = URL(option.downloadUrl)
            val conn = (url.openConnection() as HttpURLConnection).apply {
                instanceFollowRedirects = true
                connectTimeout = 15_000
                readTimeout = 15_000
                setRequestProperty(
                    "User-Agent",
                    "Mozilla/5.0 (Linux; Android 14) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0 Mobile Safari/537.36"
                )
                if (existingBytes > 0L) {
                    setRequestProperty("Range", "bytes=$existingBytes-")
                }
            }

            val code = conn.responseCode
            val supportsResume = (code == HttpURLConnection.HTTP_PARTIAL)
            val startOffset = if (supportsResume) existingBytes else 0L
            if (!supportsResume && partFile.exists()) {
                partFile.delete()
            }

            val contentLen = conn.contentLengthLong
            val totalBytes = if (contentLen > 0) startOffset + contentLen else -1L
            var downloaded = startOffset

            conn.inputStream.use { input ->
                FileOutputStream(partFile, supportsResume).use { output ->
                    val buffer = ByteArray(16 * 1024)
                    var lastReportTime = System.currentTimeMillis()
                    var bytesSinceLastReport = 0L

                    while (currentCoroutineContext().isActive) {
                        if (cancelFlag.get()) {
                            conn.disconnect()
                            partFile.delete()
                            return@runCatching DownloadOutcome(
                                completed = false,
                                paused = false,
                                fileName = finalFileName
                            )
                        }
                        if (pauseFlag.get()) {
                            conn.disconnect()
                            onProgress(downloaded, totalBytes, 0L)
                            return@runCatching DownloadOutcome(
                                completed = false,
                                paused = true,
                                fileName = finalFileName
                            )
                        }

                        val read = input.read(buffer)
                        if (read == -1) break

                        output.write(buffer, 0, read)
                        downloaded += read
                        bytesSinceLastReport += read

                        val now = System.currentTimeMillis()
                        val elapsed = now - lastReportTime
                        if (elapsed >= 350L) {
                            val speedBps = (bytesSinceLastReport * 1000L) / elapsed.coerceAtLeast(1L)
                            onProgress(downloaded, totalBytes, speedBps)
                            lastReportTime = now
                            bytesSinceLastReport = 0L
                        }
                    }
                    output.flush()
                }
            }
            conn.disconnect()
            onProgress(downloaded, totalBytes.coerceAtLeast(downloaded), 0L)

            exportToPublicDownloads(context, partFile, finalFileName, option.extension)
            partFile.delete()

            DownloadOutcome(
                completed = true,
                paused = false,
                fileName = finalFileName
            )
        }
    }

    private fun exportToPublicDownloads(
        context: Context,
        sourceFile: File,
        fileName: String,
        ext: String
    ) {
        val mime = when (ext.lowercase()) {
            "m4a", "mp3" -> "audio/mp4"
            "webm" -> "video/webm"
            else -> "video/mp4"
        }

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, fileName)
                put(MediaStore.Downloads.MIME_TYPE, mime)
                put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/V-dl Pro")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val resolver = context.contentResolver
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
            if (uri != null) {
                resolver.openOutputStream(uri)?.use { out ->
                    sourceFile.inputStream().use { inp -> inp.copyTo(out) }
                }
                values.clear()
                values.put(MediaStore.Downloads.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
        } else {
            @Suppress("DEPRECATION")
            val dir = File(
                Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_DOWNLOADS),
                "V-dl Pro"
            )
            if (!dir.exists()) dir.mkdirs()
            val dest = File(dir, fileName)
            sourceFile.copyTo(dest, overwrite = true)
            MediaScannerConnection.scanFile(context, arrayOf(dest.absolutePath), arrayOf(mime), null)
        }
    }

    data class EngineUpdateResult(
        val updated: Boolean,
        val latestVersion: String
    )

    suspend fun checkEngineUpdate(currentVersion: String): Result<EngineUpdateResult> = withContext(Dispatchers.IO) {
        runCatching {
            val url = URL("https://api.github.com/repos/Alirezazxi/All-Video-Downloader-Android-/releases/latest")
            val conn = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 8_000
                readTimeout = 8_000
                setRequestProperty("Accept", "application/vnd.github+json")
                setRequestProperty("User-Agent", "V-dl-Pro-Android")
            }
            val code = conn.responseCode
            if (code in 200..299) {
                val body = conn.inputStream.bufferedReader().use { it.readText() }
                conn.disconnect()
                val json = JSONObject(body)
                val tag = json.optString("tag_name", "").ifBlank { currentVersion }
                val latestLabel = "$tag - Core"
                EngineUpdateResult(
                    updated = latestLabel != currentVersion,
                    latestVersion = latestLabel
                )
            } else {
                conn.disconnect()
                EngineUpdateResult(updated = false, latestVersion = currentVersion)
            }
        }
    }
}
