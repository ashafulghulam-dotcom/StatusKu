package com.example.data.network

import com.example.data.media.MediaStoreHelper
import com.example.data.model.AnalyzedMedia
import com.example.data.model.MediaType
import com.example.data.model.SocialPlatform
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.URI
import java.net.URLDecoder
import java.net.URLEncoder
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import java.util.regex.Pattern

class SocialMediaExtractor(
    private val mediaStoreHelper: MediaStoreHelper
) {
    private val cookieStore = ConcurrentHashMap<String, MutableList<Cookie>>()

    private val cookieJar = object : CookieJar {
        override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
            val host = url.host
            val list = cookieStore.getOrPut(host) { mutableListOf() }
            synchronized(list) {
                cookies.forEach { incoming ->
                    list.removeAll { it.name == incoming.name && it.path == incoming.path }
                    if (incoming.expiresAt > System.currentTimeMillis()) {
                        list.add(incoming)
                    }
                }
            }
        }

        override fun loadForRequest(url: HttpUrl): List<Cookie> {
            val now = System.currentTimeMillis()
            val result = mutableListOf<Cookie>()
            cookieStore.forEach { (_, list) ->
                synchronized(list) {
                    list.removeAll { it.expiresAt <= now }
                    list.forEach { cookie ->
                        if (cookie.matches(url)) {
                            result.add(cookie)
                        }
                    }
                }
            }
            return result
        }
    }

    private val client: OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(30, TimeUnit.SECONDS)
        .build()

    sealed interface ExtractResult {
        data class Success(
            val media: AnalyzedMedia,
            val alternatives: List<AnalyzedMedia> = emptyList()
        ) : ExtractResult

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
            lower.contains("tiktok.com") || lower.contains("vm.tiktok") || lower.contains("vt.tiktok") -> SocialPlatform.TIKTOK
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

        val normalizedUrl = normalizeInputUrl(extractedUrl)
        if (!isSafePublicHttpsUrl(normalizedUrl)) {
            return@withContext ExtractResult.Failure(
                title = "Alamat tautan tidak didukung",
                detail = "Demi keamanan, hanya tautan publik HTTPS yang dapat diproses."
            )
        }

        val platform = detectPlatform(normalizedUrl)

        try {
            // Fast path: dedicated multi-strategy extractors for major social platforms
            when (platform) {
                SocialPlatform.FACEBOOK -> {
                    val fbResult = extractFacebook(normalizedUrl)
                    if (fbResult != null) return@withContext fbResult
                }
                SocialPlatform.TIKTOK -> {
                    val ttResult = extractTikTok(normalizedUrl)
                    if (ttResult != null) return@withContext ttResult
                }
                SocialPlatform.TWITTER -> {
                    val xResult = extractTwitterX(normalizedUrl)
                    if (xResult != null) return@withContext xResult
                }
                SocialPlatform.INSTAGRAM -> {
                    val igResult = extractInstagram(normalizedUrl)
                    if (igResult != null) return@withContext igResult
                }
                SocialPlatform.PINTEREST -> {
                    val pinResult = extractPinterest(normalizedUrl)
                    if (pinResult != null) return@withContext pinResult
                }
                SocialPlatform.THREADS -> {
                    val thResult = extractWithCrawlerOg(normalizedUrl, SocialPlatform.THREADS)
                    if (thResult != null) return@withContext thResult
                }
                else -> Unit
            }

            // Generic path: direct media file check or standard browser HTML fetch + OG/JSON parse
            return@withContext fetchGenericOrDirect(normalizedUrl, platform)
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

            val referer = when (media.platform) {
                SocialPlatform.FACEBOOK -> "https://www.facebook.com/"
                SocialPlatform.INSTAGRAM -> "https://www.instagram.com/"
                SocialPlatform.TIKTOK -> "https://www.tiktok.com/"
                SocialPlatform.TWITTER -> "https://x.com/"
                SocialPlatform.PINTEREST -> "https://www.pinterest.com/"
                SocialPlatform.THREADS -> "https://www.threads.net/"
                else -> media.originalUrl
            }

            val request = Request.Builder()
                .url(media.mediaUrl)
                .header("User-Agent", DESKTOP_CHROME_UA)
                .header("Accept", "*/*")
                .header("Referer", referer)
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
                mediaStoreHelper.writeStreamToGallery(
                    inputStream = body.byteStream(),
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

    // -------------------------------------------------------------------------
    // FACEBOOK EXTRACTOR (fixes HTTP 400 + /share/ + fb.watch + reels + watch)
    // -------------------------------------------------------------------------
    private fun extractFacebook(inputUrl: String): ExtractResult? {
        // Resolve short links (/share/v/..., /share/r/..., fb.watch/...) first with proper headers
        val resolvedUrl = resolveRedirectUrl(inputUrl, DESKTOP_CHROME_UA) ?: inputUrl
        val candidates = linkedSetOf(resolvedUrl)

        val encodedHref = URLEncoder.encode(resolvedUrl, "UTF-8")
        candidates.add("https://www.facebook.com/plugins/video.php?href=$encodedHref&show_text=false")

        val toMobile = toSubdomainUrl(resolvedUrl, "m.facebook.com")
        val toBasic = toSubdomainUrl(resolvedUrl, "mbasic.facebook.com")
        val toWeb = toSubdomainUrl(resolvedUrl, "www.facebook.com")
        candidates.add(toWeb)
        candidates.add(toMobile)

        var lastHttpCode: Int? = null
        var fallbackPhoto: AnalyzedMedia? = null

        // Strategy 1: Desktop Chrome headers (prevents Facebook 400 error!)
        for (target in candidates) {
            if (!isSafePublicHttpsUrl(target)) continue
            val resp = executeHtmlGet(target, desktopBrowserHeaders())
            if (resp == null) continue
            lastHttpCode = resp.code
            if (resp.isOk && resp.body.isNotBlank()) {
                val found = parseFacebookHtml(resp.body, inputUrl, resp.finalUrl)
                if (found is ExtractResult.Success) {
                    if (found.media.mediaType == MediaType.VIDEO) return found
                    if (fallbackPhoto == null) fallbackPhoto = found.media
                }
            }
        }

        // Strategy 2: Crawler UA (often exposes direct og:video & high-res og:image)
        for (target in listOf(resolvedUrl, toWeb, toMobile).distinct()) {
            if (!isSafePublicHttpsUrl(target)) continue
            val resp = executeHtmlGet(target, crawlerHeaders(CRAWLER_FB_UA))
            if (resp == null) continue
            if (resp.code in 200..299 && resp.body.isNotBlank()) {
                val found = parseFacebookHtml(resp.body, inputUrl, resp.finalUrl)
                if (found is ExtractResult.Success) {
                    if (found.media.mediaType == MediaType.VIDEO) return found
                    if (fallbackPhoto == null) fallbackPhoto = found.media
                }
            }
        }

        // Strategy 3: mbasic.facebook.com video_redirect/?src=...
        if (isSafePublicHttpsUrl(toBasic)) {
            val resp = executeHtmlGet(toBasic, mobileBrowserHeaders())
            if (resp != null && resp.isOk && resp.body.isNotBlank()) {
                val redirectSrc = Regex("""/video_redirect/\?src=([^"'\s&]+)""", RegexOption.IGNORE_CASE)
                    .find(resp.body)?.groupValues?.getOrNull(1)
                if (redirectSrc != null) {
                    val decodedVideo = runCatching {
                        URLDecoder.decode(decodeHtmlEntities(redirectSrc), "UTF-8")
                    }.getOrNull()
                    if (decodedVideo != null && isSafePublicHttpsUrl(normalizeInputUrl(decodedVideo))) {
                        val videoUrl = normalizeInputUrl(decodedVideo)
                        return ExtractResult.Success(
                            AnalyzedMedia(
                                originalUrl = inputUrl,
                                mediaUrl = videoUrl,
                                title = "Video Facebook",
                                thumbnailUrl = fallbackPhoto?.thumbnailUrl,
                                mediaType = MediaType.VIDEO,
                                mimeType = "video/mp4",
                                fileExtension = "mp4",
                                platform = SocialPlatform.FACEBOOK,
                                qualityLabel = "SD"
                            )
                        )
                    }
                }
                val found = parseFacebookHtml(resp.body, inputUrl, resp.finalUrl)
                if (found is ExtractResult.Success) {
                    if (found.media.mediaType == MediaType.VIDEO) return found
                    if (fallbackPhoto == null) fallbackPhoto = found.media
                }
            }
        }

        if (fallbackPhoto != null) {
            return ExtractResult.Success(fallbackPhoto)
        }

        val detail = if (lastHttpCode == 400 || lastHttpCode == 403) {
            "Facebook membatasi akses langsung ke postingan ini (kode $lastHttpCode). Pastikan postingan bersifat Publik (bukan grup privat/teman saja), atau bagikan media langsung ke StatusKu."
        } else {
            "Video/foto publik tidak ditemukan pada tautan Facebook ini. Jika postingan ada di akun privat atau memerlukan login, buka lewat browser."
        }

        return ExtractResult.Failure(
            title = if (lastHttpCode != null && lastHttpCode >= 400) {
                "Facebook membatasi akses ($lastHttpCode)"
            } else {
                "Media Facebook tidak ditemukan"
            },
            detail = detail,
            openableUrl = resolvedUrl
        )
    }

    internal fun parseFacebookHtml(
        html: String,
        originalUrl: String,
        finalUrl: String
    ): ExtractResult? {
        val cleanTitle = extractCleanTitle(html, SocialPlatform.FACEBOOK)
        val thumb = extractBestOgImage(html, finalUrl)

        val hdCandidates = mutableListOf<String>()
        val sdCandidates = mutableListOf<String>()

        val hdKeys = listOf(
            "browser_native_hd_url",
            "playable_url_quality_hd",
            "hd_src_no_ratelimit",
            "hd_src"
        )
        val sdKeys = listOf(
            "browser_native_sd_url",
            "playable_url",
            "sd_src_no_ratelimit",
            "sd_src"
        )

        hdKeys.forEach { key ->
            findAllJsonStringValues(html, key).forEach { value ->
                val url = unescapeJsonUrl(value)
                if (url != null && isSafePublicHttpsUrl(url)) hdCandidates.add(url)
            }
        }
        sdKeys.forEach { key ->
            findAllJsonStringValues(html, key).forEach { value ->
                val url = unescapeJsonUrl(value)
                if (url != null && isSafePublicHttpsUrl(url)) sdCandidates.add(url)
            }
        }

        // Also check progressive_url (new Facebook Reels / Watch JSON format)
        Regex(""""progressive_url"\s*:\s*"(https?:[^"]+)"""", RegexOption.IGNORE_CASE)
            .findAll(html)
            .forEach { match ->
                val url = unescapeJsonUrl(match.groupValues[1])
                if (url != null && isSafePublicHttpsUrl(url)) {
                    if (url.contains("hd", ignoreCase = true)) hdCandidates.add(url)
                    else sdCandidates.add(url)
                }
            }

        // Standard og:video tags
        listOfNotNull(
            findMetaContent(html, "og:video:secure_url"),
            findMetaContent(html, "og:video:url"),
            findMetaContent(html, "og:video"),
            findMetaContent(html, "twitter:player:stream")
        ).forEach { raw ->
            val url = resolveAndValidateUrl(raw, finalUrl)
            if (url != null && !url.contains(".m3u8") && !url.contains(".mpd") && !url.contains("plugins/video")) {
                sdCandidates.add(url)
            }
        }

        // Fallback scan for direct fbcdn.net .mp4 URLs inside script payloads
        if (hdCandidates.isEmpty() && sdCandidates.isEmpty()) {
            Regex("""https?:\\?/\\?/[^"'\s<>]*fbcdn\.net[^"'\s<>]*\.mp4[^"'\s<>]*""", RegexOption.IGNORE_CASE)
                .findAll(html)
                .take(6)
                .forEach { match ->
                    val url = unescapeJsonUrl(match.value)
                    if (url != null && isSafePublicHttpsUrl(url)) sdCandidates.add(url)
                }
        }

        val uniqueHd = hdCandidates.distinct()
        val uniqueSd = sdCandidates.distinct().filter { it !in uniqueHd }

        val items = mutableListOf<AnalyzedMedia>()
        uniqueHd.firstOrNull()?.let { hdUrl ->
            items.add(
                AnalyzedMedia(
                    originalUrl = originalUrl,
                    mediaUrl = hdUrl,
                    title = cleanTitle,
                    thumbnailUrl = thumb,
                    mediaType = MediaType.VIDEO,
                    mimeType = "video/mp4",
                    fileExtension = "mp4",
                    platform = SocialPlatform.FACEBOOK,
                    qualityLabel = "HD"
                )
            )
        }
        uniqueSd.firstOrNull()?.let { sdUrl ->
            items.add(
                AnalyzedMedia(
                    originalUrl = originalUrl,
                    mediaUrl = sdUrl,
                    title = cleanTitle,
                    thumbnailUrl = thumb,
                    mediaType = MediaType.VIDEO,
                    mimeType = "video/mp4",
                    fileExtension = "mp4",
                    platform = SocialPlatform.FACEBOOK,
                    qualityLabel = "SD"
                )
            )
        }

        if (items.isNotEmpty()) {
            return ExtractResult.Success(
                media = items.first(),
                alternatives = items.drop(1)
            )
        }

        // Check for high-res Facebook photo post
        val photoCandidates = mutableListOf<String>()
        findAllJsonStringValues(html, "uri")
            .filter { it.contains("scontent", ignoreCase = true) }
            .forEach { raw ->
                unescapeJsonUrl(raw)?.takeIf { isSafePublicHttpsUrl(it) && !isTinyAvatarUrl(it) }
                    ?.let { photoCandidates.add(it) }
            }
        thumb?.takeIf { !isGenericLogoUrl(it) }?.let { photoCandidates.add(0, it) }

        val bestPhoto = photoCandidates.firstOrNull()
        if (bestPhoto != null) {
            val ext = extensionFromMimeOrUrl("image/jpeg", bestPhoto, MediaType.PHOTO)
            return ExtractResult.Success(
                AnalyzedMedia(
                    originalUrl = originalUrl,
                    mediaUrl = bestPhoto,
                    title = cleanTitle,
                    thumbnailUrl = bestPhoto,
                    mediaType = MediaType.PHOTO,
                    mimeType = MediaStoreHelper.guessMimeType(ext, MediaType.PHOTO),
                    fileExtension = ext,
                    platform = SocialPlatform.FACEBOOK,
                    qualityLabel = "Foto"
                )
            )
        }

        return null
    }

    // -------------------------------------------------------------------------
    // TIKTOK EXTRACTOR (TikWM public JSON API -> no-watermark HD/SD & slideshow)
    // -------------------------------------------------------------------------
    private fun extractTikTok(inputUrl: String): ExtractResult? {
        val resolvedUrl = resolveRedirectUrl(inputUrl, MOBILE_CHROME_UA) ?: inputUrl
        val encoded = URLEncoder.encode(resolvedUrl, "UTF-8")
        val apiUrl = "https://www.tikwm.com/api/?url=$encoded&hd=1"

        val apiResp = executeSimpleGet(
            apiUrl,
            mapOf(
                "User-Agent" to DESKTOP_CHROME_UA,
                "Accept" to "application/json,text/plain,*/*"
            )
        )
        if (apiResp != null && apiResp.isOk && apiResp.body.startsWith("{")) {
            val parsed = parseTikWmJson(apiResp.body, inputUrl)
            if (parsed != null) return parsed
        }

        // Fallback: HTML crawler OG extraction
        return extractWithCrawlerOg(resolvedUrl, SocialPlatform.TIKTOK)
    }

    internal fun parseTikWmJson(jsonText: String, originalUrl: String): ExtractResult? {
        return runCatching {
            val root = JSONObject(jsonText)
            if (root.optInt("code", -1) != 0) return null
            val data = root.optJSONObject("data") ?: return null
            val title = data.optString("title").trim().take(90).ifBlank { "Video TikTok" }
            val cover = absolutizeTikWmUrl(data.optString("cover").ifBlank { data.optString("origin_cover") })

            // Check photo slideshow mode first
            val images: JSONArray? = data.optJSONArray("images")
            if (images != null && images.length() > 0) {
                val photoItems = mutableListOf<AnalyzedMedia>()
                for (i in 0 until images.length()) {
                    val imgUrl = absolutizeTikWmUrl(images.optString(i)) ?: continue
                    if (!isSafePublicHttpsUrl(imgUrl)) continue
                    val ext = extensionFromMimeOrUrl("image/jpeg", imgUrl, MediaType.PHOTO)
                    photoItems.add(
                        AnalyzedMedia(
                            originalUrl = originalUrl,
                            mediaUrl = imgUrl,
                            title = "$title (${i + 1}/${images.length()})",
                            thumbnailUrl = imgUrl,
                            mediaType = MediaType.PHOTO,
                            mimeType = MediaStoreHelper.guessMimeType(ext, MediaType.PHOTO),
                            fileExtension = ext,
                            platform = SocialPlatform.TIKTOK,
                            qualityLabel = "Foto ${i + 1}"
                        )
                    )
                }
                if (photoItems.isNotEmpty()) {
                    return ExtractResult.Success(
                        media = photoItems.first(),
                        alternatives = photoItems.drop(1)
                    )
                }
            }

            val hdPlay = absolutizeTikWmUrl(data.optString("hdplay"))
            val play = absolutizeTikWmUrl(data.optString("play"))
            val hdSize = data.optLong("hd_size", -1L)
            val sdSize = data.optLong("size", -1L)

            val videoItems = mutableListOf<AnalyzedMedia>()
            if (hdPlay != null && isSafePublicHttpsUrl(hdPlay)) {
                videoItems.add(
                    AnalyzedMedia(
                        originalUrl = originalUrl,
                        mediaUrl = hdPlay,
                        title = title,
                        thumbnailUrl = cover,
                        mediaType = MediaType.VIDEO,
                        mimeType = "video/mp4",
                        fileExtension = "mp4",
                        platform = SocialPlatform.TIKTOK,
                        estimatedSizeBytes = hdSize,
                        qualityLabel = "HD Tanpa Watermark"
                    )
                )
            }
            if (play != null && isSafePublicHttpsUrl(play) && play != hdPlay) {
                videoItems.add(
                    AnalyzedMedia(
                        originalUrl = originalUrl,
                        mediaUrl = play,
                        title = title,
                        thumbnailUrl = cover,
                        mediaType = MediaType.VIDEO,
                        mimeType = "video/mp4",
                        fileExtension = "mp4",
                        platform = SocialPlatform.TIKTOK,
                        estimatedSizeBytes = sdSize,
                        qualityLabel = "SD Tanpa Watermark"
                    )
                )
            }
            if (videoItems.isNotEmpty()) {
                ExtractResult.Success(
                    media = videoItems.first(),
                    alternatives = videoItems.drop(1)
                )
            } else {
                null
            }
        }.getOrNull()
    }

    private fun absolutizeTikWmUrl(raw: String?): String? {
        if (raw.isNullOrBlank()) return null
        val trimmed = raw.trim()
        return when {
            trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("http://") -> normalizeInputUrl(trimmed)
            trimmed.startsWith("/") -> "https://www.tikwm.com$trimmed"
            else -> null
        }
    }

    // -------------------------------------------------------------------------
    // X / TWITTER EXTRACTOR (FxTwitter / VxTwitter public JSON API)
    // -------------------------------------------------------------------------
    private fun extractTwitterX(inputUrl: String): ExtractResult? {
        val resolvedUrl = resolveRedirectUrl(inputUrl, DESKTOP_CHROME_UA) ?: inputUrl
        val statusId = Regex("""/status/(\d+)""").find(resolvedUrl)?.groupValues?.getOrNull(1)

        if (statusId != null) {
            val apiEndpoints = listOf(
                "https://api.fxtwitter.com/status/$statusId",
                "https://api.vxtwitter.com/Twitter/status/$statusId"
            )
            for (endpoint in apiEndpoints) {
                val resp = executeSimpleGet(
                    endpoint,
                    mapOf("User-Agent" to DESKTOP_CHROME_UA, "Accept" to "application/json")
                )
                if (resp != null && resp.isOk && resp.body.startsWith("{")) {
                    val parsed = parseFxTwitterJson(resp.body, inputUrl)
                        ?: parseVxTwitterJson(resp.body, inputUrl)
                    if (parsed != null) return parsed
                }
            }
        }

        return extractWithCrawlerOg(resolvedUrl, SocialPlatform.TWITTER, "Twitterbot/1.0")
    }

    internal fun parseFxTwitterJson(jsonText: String, originalUrl: String): ExtractResult? {
        return runCatching {
            val root = JSONObject(jsonText)
            val tweet = root.optJSONObject("tweet") ?: return null
            val text = tweet.optString("text").trim().take(90).ifBlank { "Media X / Twitter" }
            val mediaObj = tweet.optJSONObject("media") ?: return null
            val items = mutableListOf<AnalyzedMedia>()

            val videos = mediaObj.optJSONArray("videos")
            if (videos != null) {
                for (i in 0 until videos.length()) {
                    val v = videos.optJSONObject(i) ?: continue
                    val vUrl = normalizeInputUrl(v.optString("url"))
                    val thumb = v.optString("thumbnail_url").takeIf { it.isNotBlank() }
                    if (isSafePublicHttpsUrl(vUrl)) {
                        items.add(
                            AnalyzedMedia(
                                originalUrl = originalUrl,
                                mediaUrl = vUrl,
                                title = text,
                                thumbnailUrl = thumb,
                                mediaType = MediaType.VIDEO,
                                mimeType = "video/mp4",
                                fileExtension = "mp4",
                                platform = SocialPlatform.TWITTER,
                                qualityLabel = if (videos.length() > 1) "Video ${i + 1}" else "MP4"
                            )
                        )
                    }
                }
            }

            val photos = mediaObj.optJSONArray("photos")
            if (photos != null) {
                for (i in 0 until photos.length()) {
                    val p = photos.optJSONObject(i) ?: continue
                    val pUrl = normalizeInputUrl(p.optString("url"))
                    if (isSafePublicHttpsUrl(pUrl)) {
                        val ext = extensionFromMimeOrUrl("image/jpeg", pUrl, MediaType.PHOTO)
                        items.add(
                            AnalyzedMedia(
                                originalUrl = originalUrl,
                                mediaUrl = pUrl,
                                title = if (photos.length() > 1) "$text (${i + 1}/${photos.length()})" else text,
                                thumbnailUrl = pUrl,
                                mediaType = MediaType.PHOTO,
                                mimeType = MediaStoreHelper.guessMimeType(ext, MediaType.PHOTO),
                                fileExtension = ext,
                                platform = SocialPlatform.TWITTER,
                                qualityLabel = if (photos.length() > 1) "Foto ${i + 1}" else "Foto"
                            )
                        )
                    }
                }
            }

            if (items.isNotEmpty()) {
                ExtractResult.Success(items.first(), items.drop(1))
            } else {
                null
            }
        }.getOrNull()
    }

    private fun parseVxTwitterJson(jsonText: String, originalUrl: String): ExtractResult? {
        return runCatching {
            val root = JSONObject(jsonText)
            val text = root.optString("text").trim().take(90).ifBlank { "Media X / Twitter" }
            val mediaExtended = root.optJSONArray("media_extended") ?: return null
            val items = mutableListOf<AnalyzedMedia>()
            for (i in 0 until mediaExtended.length()) {
                val obj = mediaExtended.optJSONObject(i) ?: continue
                val url = normalizeInputUrl(obj.optString("url"))
                if (!isSafePublicHttpsUrl(url)) continue
                val isVideo = obj.optString("type").equals("video", ignoreCase = true) ||
                    obj.optString("type").equals("gif", ignoreCase = true)
                val type = if (isVideo) MediaType.VIDEO else MediaType.PHOTO
                val thumb = obj.optString("thumbnail_url").takeIf { it.isNotBlank() } ?: if (!isVideo) url else null
                val ext = extensionFromMimeOrUrl(if (isVideo) "video/mp4" else "image/jpeg", url, type)
                items.add(
                    AnalyzedMedia(
                        originalUrl = originalUrl,
                        mediaUrl = url,
                        title = text,
                        thumbnailUrl = thumb,
                        mediaType = type,
                        mimeType = MediaStoreHelper.guessMimeType(ext, type),
                        fileExtension = ext,
                        platform = SocialPlatform.TWITTER,
                        qualityLabel = if (isVideo) "MP4" else "Foto ${i + 1}"
                    )
                )
            }
            if (items.isNotEmpty()) ExtractResult.Success(items.first(), items.drop(1)) else null
        }.getOrNull()
    }

    // -------------------------------------------------------------------------
    // INSTAGRAM EXTRACTOR (embed/captioned + crawler OG)
    // -------------------------------------------------------------------------
    private fun extractInstagram(inputUrl: String): ExtractResult? {
        val resolvedUrl = resolveRedirectUrl(inputUrl, DESKTOP_CHROME_UA) ?: inputUrl
        val shortcodeMatch = Regex("""instagram\.com/(?:[^/]+/)?(p|reel|reels|tv)/([A-Za-z0-9_-]+)""", RegexOption.IGNORE_CASE)
            .find(resolvedUrl)
        val kind = shortcodeMatch?.groupValues?.getOrNull(1)?.lowercase(Locale.ROOT)
        val code = shortcodeMatch?.groupValues?.getOrNull(2)

        if (code != null) {
            val embedUrls = listOf(
                "https://www.instagram.com/${if (kind == "p") "p" else "reel"}/$code/embed/captioned/",
                "https://www.instagram.com/p/$code/embed/captioned/"
            ).distinct()

            for (embedUrl in embedUrls) {
                val resp = executeHtmlGet(embedUrl, desktopBrowserHeaders())
                if (resp != null && resp.isOk && resp.body.isNotBlank()) {
                    val parsed = parseInstagramEmbedHtml(resp.body, inputUrl, embedUrl)
                    if (parsed != null) return parsed
                }
            }
        }

        return extractWithCrawlerOg(resolvedUrl, SocialPlatform.INSTAGRAM)
    }

    internal fun parseInstagramEmbedHtml(
        html: String,
        originalUrl: String,
        finalUrl: String
    ): ExtractResult? {
        val title = findMetaContent(html, "og:title")
            ?.let { decodeHtmlEntities(it).trim().take(90) }
            ?.takeIf { it.isNotBlank() }
            ?: "Media Instagram"

        val videoUrl = findAllJsonStringValues(html, "video_url")
            .mapNotNull { unescapeJsonUrl(it) }
            .firstOrNull { isSafePublicHttpsUrl(it) }
            ?: Regex("""<video[^>]+src=["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
                .find(html)?.groupValues?.getOrNull(1)
                ?.let { decodeHtmlEntities(it) }
                ?.takeIf { isSafePublicHttpsUrl(it) }

        val embedImg = Regex("""<img[^>]+class=["'][^"']*EmbeddedMediaImage[^"']*["'][^>]+src=["']([^"']+)["']""", RegexOption.IGNORE_CASE)
            .find(html)?.groupValues?.getOrNull(1)
            ?.let { resolveAndValidateUrl(it, finalUrl) }
            ?: findAllJsonStringValues(html, "display_url")
                .mapNotNull { unescapeJsonUrl(it) }
                .firstOrNull { isSafePublicHttpsUrl(it) }
            ?: extractBestOgImage(html, finalUrl)

        if (videoUrl != null) {
            return ExtractResult.Success(
                AnalyzedMedia(
                    originalUrl = originalUrl,
                    mediaUrl = videoUrl,
                    title = title,
                    thumbnailUrl = embedImg,
                    mediaType = MediaType.VIDEO,
                    mimeType = "video/mp4",
                    fileExtension = "mp4",
                    platform = SocialPlatform.INSTAGRAM,
                    qualityLabel = "MP4"
                )
            )
        }
        if (embedImg != null && !isGenericLogoUrl(embedImg)) {
            val ext = extensionFromMimeOrUrl("image/jpeg", embedImg, MediaType.PHOTO)
            return ExtractResult.Success(
                AnalyzedMedia(
                    originalUrl = originalUrl,
                    mediaUrl = embedImg,
                    title = title,
                    thumbnailUrl = embedImg,
                    mediaType = MediaType.PHOTO,
                    mimeType = MediaStoreHelper.guessMimeType(ext, MediaType.PHOTO),
                    fileExtension = ext,
                    platform = SocialPlatform.INSTAGRAM,
                    qualityLabel = "Foto"
                )
            )
        }
        return null
    }

    // -------------------------------------------------------------------------
    // PINTEREST EXTRACTOR (pin.it redirect + v1.pinimg.com MP4 / high-res img)
    // -------------------------------------------------------------------------
    private fun extractPinterest(inputUrl: String): ExtractResult? {
        val resolvedUrl = resolveRedirectUrl(inputUrl, DESKTOP_CHROME_UA) ?: inputUrl
        val resp = executeHtmlGet(resolvedUrl, desktopBrowserHeaders()) ?: return null
        if (!resp.isOk || resp.body.isBlank()) return null

        val html = resp.body
        val title = extractCleanTitle(html, SocialPlatform.PINTEREST)
        val thumb = extractBestOgImage(html, resp.finalUrl)

        val videoUrl = Regex("""https?://v\d*\.pinimg\.com/videos/[^"'\s<>]+\.mp4""", RegexOption.IGNORE_CASE)
            .findAll(html)
            .map { decodeHtmlEntities(it.value).replace("\\/", "/") }
            .firstOrNull { isSafePublicHttpsUrl(it) }

        if (videoUrl != null) {
            return ExtractResult.Success(
                AnalyzedMedia(
                    originalUrl = inputUrl,
                    mediaUrl = videoUrl,
                    title = title,
                    thumbnailUrl = thumb,
                    mediaType = MediaType.VIDEO,
                    mimeType = "video/mp4",
                    fileExtension = "mp4",
                    platform = SocialPlatform.PINTEREST,
                    qualityLabel = "MP4"
                )
            )
        }

        if (thumb != null && !isGenericLogoUrl(thumb)) {
            val ext = extensionFromMimeOrUrl("image/jpeg", thumb, MediaType.PHOTO)
            return ExtractResult.Success(
                AnalyzedMedia(
                    originalUrl = inputUrl,
                    mediaUrl = thumb,
                    title = title,
                    thumbnailUrl = thumb,
                    mediaType = MediaType.PHOTO,
                    mimeType = MediaStoreHelper.guessMimeType(ext, MediaType.PHOTO),
                    fileExtension = ext,
                    platform = SocialPlatform.PINTEREST,
                    qualityLabel = "Foto"
                )
            )
        }
        return null
    }

    // -------------------------------------------------------------------------
    // GENERIC & CRAWLER OG FALLBACKS
    // -------------------------------------------------------------------------
    private fun extractWithCrawlerOg(
        url: String,
        platform: SocialPlatform,
        userAgent: String = CRAWLER_FB_UA
    ): ExtractResult? {
        val resp = executeHtmlGet(url, crawlerHeaders(userAgent)) ?: return null
        if (!resp.isOk || resp.body.isBlank()) return null
        val parsed = parseHtmlForMedia(resp.body, resp.finalUrl, url, platform)
        return parsed?.let { ExtractResult.Success(it) }
    }

    private fun fetchGenericOrDirect(
        normalizedUrl: String,
        platform: SocialPlatform
    ): ExtractResult {
        val request = Request.Builder()
            .url(normalizedUrl)
            .apply {
                desktopBrowserHeaders().forEach { (k, v) -> header(k, v) }
            }
            .build()

        client.newCall(request).execute().use { response ->
            val finalUrl = response.request.url.toString()
            if (!response.isSuccessful) {
                return ExtractResult.Failure(
                    title = "Tidak dapat mengakses tautan (${response.code})",
                    detail = "Postingan mungkin privat, dihapus, atau dibatasi oleh ${platform.displayName}.",
                    openableUrl = normalizedUrl
                )
            }

            val contentType = response.header("Content-Type")?.lowercase(Locale.ROOT).orEmpty()
            val contentLength = response.header("Content-Length")?.toLongOrNull() ?: -1L

            if (contentType.startsWith("video/") || contentType.startsWith("image/")) {
                val isVideo = contentType.startsWith("video/")
                val mediaType = if (isVideo) MediaType.VIDEO else MediaType.PHOTO
                val ext = extensionFromMimeOrUrl(contentType, finalUrl, mediaType)
                val title = guessTitleFromUrl(finalUrl, platform, mediaType)
                return ExtractResult.Success(
                    AnalyzedMedia(
                        originalUrl = normalizedUrl,
                        mediaUrl = finalUrl,
                        title = title,
                        thumbnailUrl = if (!isVideo) finalUrl else null,
                        mediaType = mediaType,
                        mimeType = contentType.substringBefore(';').trim(),
                        fileExtension = ext,
                        platform = if (platform == SocialPlatform.WEB) SocialPlatform.DIRECT else platform,
                        estimatedSizeBytes = contentLength,
                        qualityLabel = ext.uppercase(Locale.ROOT)
                    )
                )
            }

            val htmlBody = readLimitedBody(response, maxBytes = 2_000_000)
            if (htmlBody.isBlank()) {
                return ExtractResult.Failure(
                    title = "Halaman kosong",
                    detail = "Tidak ada informasi media yang bisa dibaca dari tautan ini.",
                    openableUrl = finalUrl
                )
            }

            val parsed = parseHtmlForMedia(htmlBody, finalUrl, normalizedUrl, platform)
            if (parsed != null) {
                return ExtractResult.Success(parsed)
            }

            val platformHint = when (platform) {
                SocialPlatform.INSTAGRAM, SocialPlatform.FACEBOOK, SocialPlatform.THREADS ->
                    "${platform.displayName} membatasi pengambilan otomatis tanpa login. Pastikan postingan bersifat Publik, atau bagikan file media langsung ke StatusKu."
                SocialPlatform.YOUTUBE ->
                    "YouTube tidak menyediakan tautan unduhan langsung pada halaman standar karena pembatasan streaming platform."
                SocialPlatform.TIKTOK ->
                    "Postingan TikTok ini tidak menampilkan tautan video publik langsung. Coba buka di browser untuk memeriksa status publiknya."
                else ->
                    "Halaman ini tidak menyertakan tautan foto atau video publik yang dapat diunduh langsung. Pastikan tautan mengarah ke file media langsung atau postingan publik."
            }

            return ExtractResult.Failure(
                title = "Media langsung tidak ditemukan",
                detail = platformHint,
                openableUrl = finalUrl
            )
        }
    }

    private fun parseHtmlForMedia(
        html: String,
        finalUrl: String,
        originalUrl: String,
        platform: SocialPlatform
    ): AnalyzedMedia? {
        val cleanTitle = extractCleanTitle(html, platform)
        val resolvedImage = extractBestOgImage(html, finalUrl)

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
                platform = platform,
                qualityLabel = ext.uppercase(Locale.ROOT)
            )
        }

        if (resolvedImage != null && !isGenericLogoUrl(resolvedImage) && platform != SocialPlatform.YOUTUBE) {
            val ext = extensionFromMimeOrUrl("image/jpeg", resolvedImage, MediaType.PHOTO)
            return AnalyzedMedia(
                originalUrl = originalUrl,
                mediaUrl = resolvedImage,
                title = cleanTitle,
                thumbnailUrl = resolvedImage,
                mediaType = MediaType.PHOTO,
                mimeType = MediaStoreHelper.guessMimeType(ext, MediaType.PHOTO),
                fileExtension = ext,
                platform = platform,
                qualityLabel = "Foto"
            )
        }

        return null
    }

    // -------------------------------------------------------------------------
    // HTTP & PARSING HELPERS
    // -------------------------------------------------------------------------
    private data class HttpSnapshot(
        val code: Int,
        val finalUrl: String,
        val body: String
    ) {
        val isOk: Boolean get() = code in 200..299
    }

    private fun resolveRedirectUrl(url: String, userAgent: String): String? {
        if (!isSafePublicHttpsUrl(url)) return null
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", userAgent)
                .header("Accept", "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8")
                .header("Accept-Language", "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7")
                .build()
            client.newCall(req).execute().use { resp ->
                resp.request.url.toString()
            }
        }.getOrNull()
    }

    private fun executeHtmlGet(url: String, headers: Map<String, String>): HttpSnapshot? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .apply { headers.forEach { (k, v) -> header(k, v) } }
                .build()
            client.newCall(req).execute().use { resp ->
                HttpSnapshot(
                    code = resp.code,
                    finalUrl = resp.request.url.toString(),
                    body = readLimitedBody(resp, maxBytes = 2_500_000)
                )
            }
        }.getOrNull()
    }

    private fun executeSimpleGet(url: String, headers: Map<String, String>): HttpSnapshot? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .apply { headers.forEach { (k, v) -> header(k, v) } }
                .build()
            client.newCall(req).execute().use { resp ->
                HttpSnapshot(
                    code = resp.code,
                    finalUrl = resp.request.url.toString(),
                    body = readLimitedBody(resp, maxBytes = 500_000)
                )
            }
        }.getOrNull()
    }

    private fun desktopBrowserHeaders(): Map<String, String> = mapOf(
        "User-Agent" to DESKTOP_CHROME_UA,
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,image/apng,*/*;q=0.8",
        "Accept-Language" to "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7",
        "Sec-Fetch-Dest" to "document",
        "Sec-Fetch-Mode" to "navigate",
        "Sec-Fetch-Site" to "none",
        "Sec-Fetch-User" to "?1",
        "Upgrade-Insecure-Requests" to "1",
        "Cache-Control" to "max-age=0"
    )

    private fun mobileBrowserHeaders(): Map<String, String> = mapOf(
        "User-Agent" to MOBILE_CHROME_UA,
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,image/avif,image/webp,*/*;q=0.8",
        "Accept-Language" to "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7",
        "Sec-Fetch-Dest" to "document",
        "Sec-Fetch-Mode" to "navigate",
        "Sec-Fetch-Site" to "none",
        "Upgrade-Insecure-Requests" to "1"
    )

    private fun crawlerHeaders(userAgent: String): Map<String, String> = mapOf(
        "User-Agent" to userAgent,
        "Accept" to "text/html,application/xhtml+xml,application/xml;q=0.9,*/*;q=0.8",
        "Accept-Language" to "id-ID,id;q=0.9,en-US;q=0.8,en;q=0.7"
    )

    private fun toSubdomainUrl(url: String, host: String): String {
        return runCatching {
            val uri = URI(url)
            val pathAndQuery = buildString {
                append(uri.rawPath ?: "/")
                if (!uri.rawQuery.isNullOrBlank()) {
                    append("?")
                    append(uri.rawQuery)
                }
            }
            "https://$host$pathAndQuery"
        }.getOrDefault(url)
    }

    private fun normalizeInputUrl(raw: String): String {
        val trimmed = raw.trim()
        return if (trimmed.startsWith("http://", ignoreCase = true)) {
            trimmed.replaceFirst(Regex("^http://", RegexOption.IGNORE_CASE), "https://")
        } else {
            trimmed
        }
    }

    private fun extractCleanTitle(html: String, platform: SocialPlatform): String {
        val rawTitle = findMetaContent(html, "og:title")
            ?: findMetaContent(html, "twitter:title")
            ?: findTagContent(html, "title")
            ?: "Media ${platform.displayName}"
        return decodeHtmlEntities(rawTitle).trim().take(90)
            .ifBlank { "Media ${platform.displayName}" }
    }

    private fun extractBestOgImage(html: String, finalUrl: String): String? {
        val rawImage = findMetaContent(html, "og:image:secure_url")
            ?: findMetaContent(html, "og:image")
            ?: findMetaContent(html, "twitter:image")
        return rawImage?.let { resolveAndValidateUrl(it, finalUrl) }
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
        return unescapeJsonUrl(raw)
    }

    private fun findAllJsonStringValues(html: String, key: String): List<String> {
        val escaped = Regex.escape(key)
        val regex = Regex(""""$escaped"\s*:\s*"((?:\\.|[^"\\])+)"""")
        return regex.findAll(html)
            .mapNotNull { it.groupValues.getOrNull(1)?.takeIf { s -> s.contains("http") } }
            .toList()
    }

    private fun findVideoSrcAttribute(html: String): String? {
        val regex = Regex("""<(?:video|source)[^>]+src\s*=\s*["'](https?://[^"']+)["']""", RegexOption.IGNORE_CASE)
        return regex.find(html)?.groupValues?.getOrNull(1)
    }

    private fun unescapeJsonUrl(raw: String): String? {
        val cleaned = raw
            .replace("\\\\/", "/")
            .replace("\\/", "/")
            .replace("\\u0026", "&")
            .replace("\\u0025", "%")
            .replace("\\u003d", "=")
            .replace("\\u003D", "=")
            .replace("\\u003f", "?")
            .replace("\\u003F", "?")
            .replace("\\u002f", "/")
            .replace("\\u002F", "/")
            .let { decodeHtmlEntities(it) }
            .trim()
        return cleaned.takeIf { it.startsWith("http://") || it.startsWith("https://") }
            ?.let { normalizeInputUrl(it) }
    }

    private fun resolveAndValidateUrl(raw: String, baseUrl: String): String? {
        val decoded = decodeHtmlEntities(raw).trim()
        if (decoded.isBlank()) return null
        val resolved = runCatching {
            val base = URI(baseUrl)
            normalizeInputUrl(base.resolve(decoded).toString())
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

    private fun isGenericLogoUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("favicon") ||
            lower.contains("fb_icon") ||
            lower.contains("static.xx.fbcdn.net/rsrc") ||
            lower.contains("sprite") ||
            lower.contains("default-avatar")
    }

    private fun isTinyAvatarUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.ROOT)
        return lower.contains("_s50x50") || lower.contains("_s100x100") || lower.contains("p50x50") || lower.contains("cp0_dst-jpg_s")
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
        val decoded = runCatching { URLDecoder.decode(lastSeg, "UTF-8") }.getOrDefault(lastSeg)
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
        val out = ByteArrayOutputStream()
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
        private const val DESKTOP_CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
        private const val MOBILE_CHROME_UA =
            "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"
        private const val CRAWLER_FB_UA = "facebookexternalhit/1.1 (+http://www.facebook.com/externalhit_uatext.php)"
        private val DIRECT_VIDEO_EXTS = setOf("mp4", "mov", "webm", "m4v", "3gp", "mkv")
        private val DIRECT_IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif")
        private val URL_PATTERN: Pattern = Pattern.compile("""https?://[^\s<>"']+""")
    }
}
