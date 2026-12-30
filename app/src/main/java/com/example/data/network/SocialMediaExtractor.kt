package com.example.data.network

import com.example.data.media.MediaStoreHelper
import com.example.data.model.AnalyzedMedia
import com.example.data.model.MediaType
import com.example.data.model.SocialPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.net.URI
import java.util.Locale
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class SocialMediaExtractor(
    private val mediaStoreHelper: MediaStoreHelper
) {
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    sealed interface ExtractResult {
        data class Success(val media: AnalyzedMedia) : ExtractResult
        data class Failure(
            val title: String,
            val detail: String,
            val openableUrl: String? = null
        ) : ExtractResult
    }

    fun detectPlatform(url: String): SocialPlatform {
        val lower = url.lowercase(Locale.ROOT)
        val pathOnly = lower.substringBefore('?').substringBefore('#')
        if (DIRECT_VIDEO_EXTS.any { pathOnly.endsWith(".$it") } ||
            DIRECT_IMAGE_EXTS.any { pathOnly.endsWith(".$it") }
        ) {
            return SocialPlatform.DIRECT
        }
        return when {
            lower.contains("instagram.com") || lower.contains("instagr.am") -> SocialPlatform.INSTAGRAM
            lower.contains("tiktok.com") || lower.contains("vm.tiktok") -> SocialPlatform.TIKTOK
            lower.contains("twitter.com") || lower.contains("x.com") || lower.contains("t.co/") -> SocialPlatform.TWITTER
            lower.contains("facebook.com") || lower.contains("fb.watch") || lower.contains("fb.com") -> SocialPlatform.FACEBOOK
            lower.contains("threads.net") -> SocialPlatform.THREADS
            lower.contains("pinterest.com") || lower.contains("pin.it") -> SocialPlatform.PINTEREST
            lower.contains("youtube.com") || lower.contains("youtu.be") -> SocialPlatform.YOUTUBE
            else -> SocialPlatform.WEB
        }
    }

    fun extractFirstUrl(rawText: String): String? {
        val trimmed = rawText.trim()
        val matcher = URL_PATTERN.matcher(trimmed)
        if (!matcher.find()) return null
        var url = matcher.group(0) ?: return null
        url = url.trimEnd('.', ',', ')', ']', ';', '>')
        return url
    }

    suspend fun analyzeUrl(rawInput: String): ExtractResult = withContext(Dispatchers.IO) {
        val extractedUrl = extractFirstUrl(rawInput)
            ?: return@withContext ExtractResult.Failure(
                title = "Tautan tidak valid",
                detail = "Pastikan kamu menempelkan tautan lengkap yang diawali dengan https://"
            )

        val normalizedUrl = if (extractedUrl.startsWith("http://", ignoreCase = true)) {
            extractedUrl.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
        } else {
            extractedUrl
        }

        if (!isSafePublicHttpsUrl(normalizedUrl)) {
            return@withContext ExtractResult.Failure(
                title = "Alamat tautan tidak didukung",
                detail = "Demi keamanan, hanya tautan publik HTTPS yang dapat diproses."
            )
        }

        val platform = detectPlatform(normalizedUrl)

        try {
            val request = Request.Builder()
                .url(normalizedUrl)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Accept", "text/html,application/xhtml+xml,video/*,image/*;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
                .build()

            client.newCall(request).execute().use { response ->
                val finalUrl = response.request.url.toString()
                if (!response.isSuccessful) {
                    return@withContext ExtractResult.Failure(
                        title = "Tidak dapat mengakses tautan (${response.code})",
                        detail = "Postingan mungkin privat, dihapus, atau dibatasi oleh ${platform.displayName}.",
                        openableUrl = normalizedUrl
                    )
                }

                val contentType = response.header("Content-Type")?.lowercase(Locale.ROOT).orEmpty()
                val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L

                // Case 1: Direct Video or Image response!
                if (contentType.startsWith("video/") || contentType.startsWith("image/")) {
                    val isVideo = contentType.startsWith("video/")
                    val mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO
                    val ext = extensionFromMimeOrUrl(contentType, finalUrl, mediaType)
                    val title = guessTitleFromUrl(finalUrl, platform, mediaType)
                    return@withContext ExtractResult.Success(
                        AnalyzedMedia(
                            originalUrl = normalizedUrl,
                            mediaUrl = finalUrl,
                            title = title,
                            thumbnailUrl = if (!isVideo) finalUrl else null,
                            mediaType = mediaType,
                            mimeType = contentType.substringBefore(';').trim(),
                            fileExtension = ext,
                            platform = if (platform == SocialPlatform.WEB) SocialPlatform.DIRECT else platform,
                            estimatedSizeBytes = contentLength
                        )
                    )
                }

                // Case 2: HTML page -> Parse OpenGraph / Twitter Card / JSON-LD / direct <video> URLs
                val htmlBody = readLimitedBody(response, maxBytes = 1_500_000)
                if (htmlBody.isBlank()) {
                    return@withContext ExtractResult.Failure(
                        title = "Halaman kosong",
                        detail = "Tidak ada informasi media yang bisa dibaca dari tautan ini.",
                        openableUrl = finalUrl
                    )
                }

                val parsed = parseHtmlForMedia(htmlBody, finalUrl, normalizedUrl, platform)
                if (parsed != null) {
                    return@withContext ExtractResult.Success(parsed)
                }

                val platformHint = when (platform) {
                    SocialPlatform.INSTAGRAM, SocialPlatform.FACEBOOK, SocialPlatform.THREADS ->
                        "${platform.displayName} membatasi pengambilan otomatis tanpa login. Kamu dapat membuka postingan di browser atau membagikan file media langsung ke StatusKu."
                    SocialPlatform.YOUTUBE ->
                        "YouTube tidak menyediakan tautan unduhan langsung pada halaman standar karena pembatasan streaming platform."
                    SocialPlatform.TIKTOK ->
                        "Postingan TikTok ini tidak menampilkan tautan video publik langsung. Coba buka di browser untuk memeriksa status publiknya."
                    else ->
                        "Halaman ini tidak menyertakan tautan foto atau video publik yang dapat diunduh langsung. Pastikan tautan mengarah ke file media langsung atau postingan publik."
                }

                ExtractResult.Failure(
                    title = "Media langsung tidak ditemukan",
                    detail = platformHint,
                    openableUrl = finalUrl
                )
            }
        } catch (e: IOException) {
            ExtractResult.Failure(
                title = "Gagal terhubung ke server",
                detail = "Periksa koneksi internetmu lalu coba lagi. (${e.localizedMessage ?: "Jaringan terputus"})",
                openableUrl = normalizedUrl
            )
        } catch (e: Exception) {
            ExtractResult.Failure(
                title = "Gagal menganalisis tautan",
                detail = e.localizedMessage ?: "Terjadi kendala saat membaca tautan.",
                openableUrl = normalizedUrl
            )
        }
    }

    suspend fun downloadToGallery(
        media: AnalyzedMedia,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<MediaStoreHelper.SaveResult> = withContext(Dispatchers.IO) {
        runCatching {
            if (!isSafePublicHttpsUrl(media.mediaUrl)) {
                error("Tautan media tidak valid atau tidak aman.")
            }
            val request = Request.Builder()
                .url(media.mediaUrl)
                .header("User-Agent", DESKTOP_USER_AGENT)
                .header("Referer", media.originalUrl)
                .build()

            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    error("Unduhan ditolak server (kode ${response.code}).")
                }
                val body = response.body ?: error("Respon media kosong.")
                val total = body.contentLength()
                val rawMime = response.header("Content-Type")?.substringBefore(';')?.trim()
                val resolvedMime = when {
                    rawMime != null && (rawMime.startsWith("image/") || rawMime.startsWith("video/")) -> rawMime
                    else -> media.mimeType
                }
                val ext = extensionFromMimeOrUrl(resolvedMime, media.mediaUrl, media.mediaType)
                val fileName = MediaStoreHelper.generateFileName(media.mediaType, ext)
                val stream = body.byteStream()
                mediaStoreHelper.writeStreamToGallery(
                    inputStream = stream,
                    rawFileName = fileName,
                    mimeType = resolvedMime,
                    mediaType = media.mediaType,
                    onBytesCopied = { copied ->
                        onProgress(copied, total)
                    }
                )
            }
        }
    }

    private fun parseHtmlForMedia(
        html: String,
        finalUrl: String,
        originalUrl: String,
        platform: SocialPlatform
    ): AnalyzedMedia? {
        val rawTitle = findMetaContent(html, "og:title")
            ?: findMetaContent(html, "twitter:title")
            ?: findTagContent(html, "title")
            ?: "Media ${platform.displayName}"
        val cleanTitle = decodeHtmlEntities(rawTitle).trim().take(90)
            .ifBlank { "Media ${platform.displayName}" }

        val rawImage = findMetaContent(html, "og:image:secure_url")
            ?: findMetaContent(html, "og:image")
            ?: findMetaContent(html, "twitter:image")
        val resolvedImage = rawImage?.let { resolveAndValidateUrl(it, finalUrl) }

        val videoCandidates = listOfNotNull(
            findMetaContent(html, "og:video:secure_url"),
            findMetaContent(html, "og:video:url"),
            findMetaContent(html, "og:video"),
            findMetaContent(html, "twitter:player:stream"),
            findJsonUrlField(html, "contentUrl"),
            findJsonUrlField(html, "video_url"),
            findVideoSrcAttribute(html)
        ).mapNotNull { resolveAndValidateUrl(it, finalUrl) }

        val directVideoUrl = videoCandidates.firstOrNull { candidate ->
            val lower = candidate.lowercase(Locale.ROOT)
            val looksPlayable = DIRECT_VIDEO_EXTS.any { lower.contains(".$it") } ||
                lower.contains("videoplayback") ||
                lower.contains("cdninstagram") ||
                lower.contains("twimg.com/ext_tw_video") ||
                lower.contains("fbcdn.net")
            looksPlayable && !lower.contains(".m3u8") && !lower.contains(".mpd")
        }

        if (directVideoUrl != null) {
            val ext = extensionFromMimeOrUrl("video/mp4", directVideoUrl, MediaType.VIDEO)
            return AnalyzedMedia(
                originalUrl = originalUrl,
                mediaUrl = directVideoUrl,
                title = cleanTitle,
                thumbnailUrl = resolvedImage,
                mediaType = MediaType.VIDEO,
                mimeType = MediaStoreHelper.guessMimeType(ext, MediaType.VIDEO),
                fileExtension = ext,
                platform = platform
            )
        }

        if (resolvedImage != null) {
            val lowerImg = resolvedImage.lowercase(Locale.ROOT)
            val isGenericLogo = lowerImg.contains("favicon") ||
                lowerImg.contains("logo") ||
                lowerImg.contains("sprite")
            if (!isGenericLogo && (platform != SocialPlatform.YOUTUBE)) {
                val ext = extensionFromMimeOrUrl("image/jpeg", resolvedImage, MediaType.PHOTO)
                return AnalyzedMedia(
                    originalUrl = originalUrl,
                    mediaUrl = resolvedImage,
                    title = cleanTitle,
                    thumbnailUrl = resolvedImage,
                    mediaType = MediaType.PHOTO,
                    mimeType = MediaStoreHelper.guessMimeType(ext, MediaType.PHOTO),
                    fileExtension = ext,
                    platform = platform
                )
            }
        }

        return null
    }

    private fun findMetaContent(html: String, propertyName: String): String? {
        val escaped = Regex.escape(propertyName)
        val patterns = listOf(
            Regex("""<meta[^>]+(?:property|name)\s*=\s*["']$escaped["'][^>]+content\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
            Regex("""<meta[^>]+content\s*=\s*["']([^"']+)["'][^>]+(?:property|name)\s*=\s*["']$escaped["']""", RegexOption.IGNORE_CASE)
        )
        for (regex in patterns) {
            val match = regex.find(html)
            if (match != null) {
                return match.groupValues[1].trim()
            }
        }
        return null
    }

    private fun findTagContent(html: String, tagName: String): String? {
        val regex = Regex("""<$tagName[^>]*>(.*?)</$tagName>""", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
        return regex.find(html)?.groupValues?.getOrNull(1)?.trim()
    }

    private fun findJsonUrlField(html: String, key: String): String? {
        val escaped = Regex.escape(key)
        val regex = Regex("""["']$escaped["']\s*:\s*["'](https?:[^"']+)["']""", RegexOption.IGNORE_CASE)
        val raw = regex.find(html)?.groupValues?.getOrNull(1) ?: return null
        return raw.replace("\\/", "/").replace("\\u0026", "&").replace("\\u002F", "/")
    }

    private fun findVideoSrcAttribute(html: String): String? {
        val regex = Regex("""<(?:video|source)[^>]+src\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        return regex.find(html)?.groupValues?.getOrNull(1)
    }

    private fun resolveAndValidateUrl(raw: String, baseUrl: String): String? {
        val decoded = decodeHtmlEntities(raw).trim()
        if (decoded.isBlank()) return null
        val resolved = runCatching {
            val base = URI(baseUrl)
            val uri = base.resolve(decoded).toString()
            if (uri.startsWith("http://", ignoreCase = true)) {
                uri.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
            } else {
                uri
            }
        }.getOrNull() ?: return null
        return resolved.takeIf { isSafePublicHttpsUrl(it) }
    }

    private fun isSafePublicHttpsUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase(Locale.ROOT) ?: return false
        if (scheme != "https") return false
        val host = uri.host?.lowercase(Locale.ROOT)?.trim() ?: return false
        if (host.isBlank()) return false
        if (host == "localhost" || host == "0.0.0.0" || host == "::1" || host.endsWith(".local")) {
            return false
        }
        val ipv4 = Regex("""^(\d{1,3})\.(\d{1,3})\.(\d{1,3})\.(\d{1,3})$""").matchEntire(host)
        if (ipv4 != null) {
            val a = ipv4.groupValues[1].toIntOrNull() ?: return false
            val b = ipv4.groupValues[2].toIntOrNull() ?: return false
            if (a == 127 || a == 10 || a == 0) return false
            if (a == 192 && b == 168) return false
            if (a == 169 && b == 254) return false
            if (a == 172 && b in 16..31) return false
        }
        return true
    }

    private fun extensionFromMimeOrUrl(mime: String, url: String, mediaType: MediaType): String {
        val cleanMime = mime.substringBefore(';').trim().lowercase(Locale.ROOT)
        when (cleanMime) {
            "video/mp4" -> return "mp4"
            "video/webm" -> return "webm"
            "video/quicktime" -> return "mov"
            "video/3gpp" -> return "3gp"
            "image/png" -> return "png"
            "image/webp" -> return "webp"
            "image/gif" -> return "gif"
            "image/jpeg", "image/jpg" -> return "jpg"
        }
        val path = url.substringBefore('?').substringBefore('#')
        val ext = path.substringAfterLast('.', "").lowercase(Locale.ROOT)
        if (ext in DIRECT_VIDEO_EXTS || ext in DIRECT_IMAGE_EXTS) return ext
        return if (mediaType == MediaType.VIDEO) "mp4" else "jpg"
    }

    private fun guessTitleFromUrl(url: String, platform: SocialPlatform, mediaType: MediaType): String {
        val lastSeg = url.substringBefore('?').substringAfterLast('/', "")
        val decoded = runCatching { java.net.URLDecoder.decode(lastSeg, "UTF-8") }.getOrDefault(lastSeg)
        if (decoded.length in 3..60 && decoded.contains('.')) {
            return decoded
        }
        val typeName = if (mediaType == MediaType.VIDEO) "Video" else "Foto"
        return "$typeName dari ${platform.displayName}"
    }

    private fun readLimitedBody(response: okhttp3.Response, maxBytes: Int): String {
        val body = response.body ?: return ""
        val stream = body.byteStream()
        val buffer = ByteArray(8192)
        val out = java.io.ByteArrayOutputStream()
        var total = 0
        while (total < maxBytes) {
            val read = stream.read(buffer, 0, minOf(buffer.size, maxBytes - total))
            if (read <= 0) break
            out.write(buffer, 0, read)
            total += read
        }
        return out.toString(Charsets.UTF_8.name())
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&#x27;", "'")
            .replace("&#x2F;", "/")
            .replace("&nbsp;", " ")
    }

    companion object {
        private const val DESKTOP_USER_AGENT =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"
        private val DIRECT_VIDEO_EXTS = setOf("mp4", "mov", "webm", "m4v", "3gp", "mkv")
        private val DIRECT_IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif")
        private val URL_PATTERN: Pattern = Pattern.compile("""https?://[^\s<>"']+""")
    }
}
