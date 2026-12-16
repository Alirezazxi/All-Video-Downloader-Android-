package com.alireza.vdlpro.data

import android.app.DownloadManager
import android.content.Context
import android.net.Uri
import android.os.Environment
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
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

            val html = conn.inputStream.bufferedReader().use { it.readText().take(250_000) }
            conn.disconnect()

            val title = extractMeta(html, "og:title")
                ?: extractHtmlTitle(html)
                ?: "Video - $host"

            val directUrls = extractVideoUrls(html)
            val bestUrl = directUrls.firstOrNull() ?: trimmed

            val qualities = if (directUrls.size > 1) {
                directUrls.take(4).mapIndexed { index, url ->
                    val label = when (index) {
                        0 -> "1080p"
                        1 -> "720p"
                        2 -> "480p"
                        else -> "360p"
                    }
                    VideoQualityOption(
                        id = label,
                        labelFa = "کیفیت - $label",
                        labelEn = "Quality - $label",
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

        val mp4Pattern = Pattern.compile("""https?://[^\s"'<>\\]+\.(?:mp4|webm|m4a)(?:\?[^\s"'<>\\]*)?""", Pattern.CASE_INSENSITIVE)
        val matcher = mp4Pattern.matcher(html)
        while (matcher.find() && found.size < 6) {
            matcher.group(0)?.let { found.add(it.replace("\\u0026", "&")) }
        }
        return found.toList()
    }

    fun enqueueDownload(
        context: Context,
        title: String,
        option: VideoQualityOption
    ): Long {
        val safeTitle = title
            .replace(Regex("[\\\\/:*?\"<>|]"), "_")
            .take(50)
            .ifBlank { "VdlPro_Video" }
        val fileName = "${safeTitle}_${option.id}.${option.extension}"

        val dm = context.getSystemService(Context.DOWNLOAD_SERVICE) as DownloadManager
        val request = DownloadManager.Request(Uri.parse(option.downloadUrl)).apply {
            setTitle(title)
            setDescription("V-dl Pro - ${option.id}")
            setNotificationVisibility(DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED)
            setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, "V-dl Pro/$fileName")
            setAllowedOverMetered(true)
            setAllowedOverRoaming(true)
        }
        return dm.enqueue(request)
    }
}
