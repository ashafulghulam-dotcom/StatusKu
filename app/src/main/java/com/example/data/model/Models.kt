package com.example.data.model

import android.net.Uri

enum class MainTab(val route: String) {
    STATUS("status"),
    SOCIAL("social"),
    SAVED("saved")
}

enum class MediaType {
    PHOTO,
    VIDEO
}

enum class MediaSource {
    WHATSAPP_STATUS,
    WHATSAPP_BUSINESS_STATUS,
    SOCIAL_DOWNLOAD,
    IMPORTED
}

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

enum class WhatsAppVariant(
    val label: String,
    val packageName: String,
    val source: MediaSource
) {
    STANDARD("WhatsApp", "com.whatsapp", MediaSource.WHATSAPP_STATUS),
    BUSINESS("WA Business", "com.whatsapp.w4b", MediaSource.WHATSAPP_BUSINESS_STATUS)
}

enum class StatusFilter {
    ALL,
    PHOTO,
    VIDEO
}

enum class SavedFilter {
    ALL,
    WA_STATUS,
    SOCIAL,
    PHOTO,
    VIDEO
}

enum class SocialPlatform(val displayName: String) {
    DIRECT("Tautan Langsung"),
    INSTAGRAM("Instagram"),
    TIKTOK("TikTok"),
    TWITTER("X / Twitter"),
    FACEBOOK("Facebook"),
    THREADS("Threads"),
    PINTEREST("Pinterest"),
    YOUTUBE("YouTube"),
    WEB("Web Lainnya")
}

data class StatusItem(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val lastModified: Long,
    val variant: WhatsAppVariant,
    val isSaved: Boolean = false
)

data class AnalyzedMedia(
    val originalUrl: String,
    val mediaUrl: String,
    val title: String,
    val thumbnailUrl: String?,
    val mediaType: MediaType,
    val mimeType: String,
    val fileExtension: String,
    val platform: SocialPlatform,
    val estimatedSizeBytes: Long = -1L,
    val qualityLabel: String? = null
)

data class DownloadTaskState(
    val url: String = "",
    val title: String = "",
    val isActive: Boolean = false,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = -1L,
    val progress: Float = 0f,
    val statusText: String = ""
)

sealed interface SocialUiResult {
    data object Idle : SocialUiResult
    data object Analyzing : SocialUiResult
    data class Preview(
        val media: AnalyzedMedia,
        val alternatives: List<AnalyzedMedia> = emptyList()
    ) : SocialUiResult
    data class Error(
        val message: String,
        val detail: String,
        val openableUrl: String? = null
    ) : SocialUiResult
}

data class ViewerPayload(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val sourceLabel: String,
    val timestamp: Long,
    val isAlreadySaved: Boolean,
    val savedRecordId: Long? = null,
    val variant: WhatsAppVariant = WhatsAppVariant.STANDARD
)
