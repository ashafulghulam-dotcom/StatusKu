package com.example.data.model

import android.net.Uri

enum class MainTab(val route: String) {
    STATUS("status"),
    SOCIAL("social"),
    TOOLS("tools"),
    STUDIO("studio"),
    SAVED("saved")
}

enum class MediaType {
    PHOTO,
    VIDEO,
    AUDIO
}

enum class MediaSource {
    WHATSAPP_STATUS,
    WHATSAPP_BUSINESS_STATUS,
    SOCIAL_DOWNLOAD,
    IMPORTED,
    COMPRESSED,
    CONVERTED,
    QUOTE_CREATED,
    WATERMARKED,
    AUDIO_EXTRACTED,
    QR_CREATED,
    STICKER_CREATED,
    BG_REMOVED,
    SCAN_CREATED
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

enum class MediaSortOption(val label: String) {
    NEWEST("Terbaru"),
    OLDEST("Terlama"),
    LARGEST("Terbesar"),
    SMALLEST("Terkecil"),
    NAME("Nama A-Z")
}

enum class StatusFilter {
    ALL,
    UNSAVED,
    SAVED,
    PHOTO,
    VIDEO
}

enum class SavedFilter {
    ALL,
    FAVORITE,
    WA_STATUS,
    SOCIAL,
    COMPRESSED,
    CONVERTED,
    STUDIO,
    IMPORTED,
    PHOTO,
    VIDEO,
    AUDIO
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
    val variant: WhatsAppVariant = WhatsAppVariant.STANDARD,
    val isFavorite: Boolean = false
)

data class ViewerSession(
    val items: List<ViewerPayload>,
    val currentIndex: Int = 0
) {
    val activeItem: ViewerPayload?
        get() = items.getOrNull(currentIndex)
}

data class MediaDetailInfo(
    val fileName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L,
    val bitrateBps: Int = 0,
    val timestamp: Long = 0L,
    val sourceLabel: String = "",
    val uriString: String = "",
    val cameraModel: String? = null,
    val dateTaken: String? = null,
    val orientationLabel: String? = null
)

enum class ToolMode(val label: String) {
    COMPRESS("Kompres"),
    CONVERT("Format"),
    EDIT_SPLIT("Edit")
}

enum class PhotoTargetSize(val label: String, val maxBytes: Long?) {
    NONE("Bebas", null),
    KB_100("< 100 KB", 100_000L),
    KB_200("< 200 KB", 200_000L),
    KB_500("< 500 KB", 500_000L),
    MB_1("< 1 MB", 1_000_000L)
}

enum class VideoTargetSize(val label: String, val maxBytes: Long?) {
    NONE("Preset", null),
    MB_10("< 10 MB", 10L * 1024 * 1024),
    MB_16("< 16 MB (WA)", 16L * 1024 * 1024)
}

enum class PhotoCropRatio(val label: String, val ratioW: Float?, val ratioH: Float?) {
    ORIGINAL("Asli", null, null),
    SQUARE("1:1", 1f, 1f),
    PORTRAIT_4_5("4:5", 4f, 5f),
    STORY_9_16("9:16", 9f, 16f),
    LANDSCAPE_16_9("16:9", 16f, 9f)
}

enum class PhotoFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val subtitle: String,
    val supportsQuality: Boolean
) {
    JPG("JPG", "jpg", "image/jpeg", "Ringan & universal", true),
    WEBP("WEBP", "webp", "image/webp", "Paling hemat ukuran", true),
    PNG("PNG", "png", "image/png", "Tajam tanpa kompresi pecah", false)
}

enum class PhotoResolutionPreset(val label: String, val maxDimensionPx: Int?) {
    ORIGINAL("Asli", null),
    HD_1920("1920px", 1920),
    STANDARD_1280("1280px", 1280),
    COMPACT_800("800px", 800)
}

enum class VideoQualityPreset(
    val label: String,
    val subtitle: String,
    val maxHeight: Int?,
    val bitrateBps: Int
) {
    ULTRA_SMALL("Super Kecil", "360p • 600 kbps", 360, 600_000),
    DATA_SAVER("Hemat Kuota", "480p • 1,2 Mbps", 480, 1_200_000),
    BALANCED("Seimbang", "720p • 2,5 Mbps", 720, 2_500_000),
    HIGH("Tinggi", "1080p • 5 Mbps", 1080, 5_000_000)
}

enum class VideoFormat(
    val label: String,
    val extension: String,
    val mimeType: String,
    val subtitle: String
) {
    MP4_H264("MP4 (H.264)", "mp4", "video/mp4", "Kompatibel semua perangkat & WA"),
    MP4_HEVC("MP4 (HEVC)", "mp4", "video/mp4", "Ukuran jauh lebih hemat"),
    THREE_GPP("3GP", "3gp", "video/3gpp", "Kontainer ringan klasik"),
    WEBM("WEBM", "webm", "video/webm", "Format web (VP8/VP9)")
}

data class SelectedToolMedia(
    val uri: Uri,
    val fileName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val sizeBytes: Long,
    val width: Int = 0,
    val height: Int = 0,
    val durationMs: Long = 0L
) {
    val currentExtension: String
        get() = fileName.substringAfterLast('.', "").uppercase().ifBlank {
            when {
                mimeType.contains("png", true) -> "PNG"
                mimeType.contains("webp", true) -> "WEBP"
                mimeType.contains("webm", true) -> "WEBM"
                mimeType.contains("3gpp", true) -> "3GP"
                mimeType.contains("mp4", true) -> "MP4"
                mimeType.contains("video", true) -> "VIDEO"
                else -> "JPG"
            }
        }
}

data class ToolProcessedResult(
    val savedRecordId: Long,
    val savedUri: Uri,
    val fileName: String,
    val mimeType: String,
    val mediaType: MediaType,
    val originalSizeBytes: Long,
    val outputSizeBytes: Long,
    val outputFormatLabel: String,
    val mode: ToolMode,
    val originalUri: Uri? = null
) {
    val savedPercent: Int
        get() = if (originalSizeBytes > 0L) {
            (((originalSizeBytes - outputSizeBytes).toDouble() / originalSizeBytes.toDouble()) * 100.0)
                .toInt()
        } else 0
}

data class BatchToolResult(
    val successCount: Int,
    val totalCount: Int,
    val totalOriginalBytes: Long,
    val totalOutputBytes: Long,
    val savedItems: List<ToolProcessedResult>
) {
    val savedPercent: Int
        get() = if (totalOriginalBytes > 0L) {
            (((totalOriginalBytes - totalOutputBytes).toDouble() / totalOriginalBytes.toDouble()) * 100.0)
                .toInt()
        } else 0
}

data class SplitVideoResult(
    val segmentCount: Int,
    val totalOutputBytes: Long,
    val segments: List<ToolProcessedResult>
)

enum class StudioTool(val label: String) {
    DIRECT_CHAT("Direct WA"),
    STICKER_MAKER("Stiker WA"),
    BG_REMOVER("Hapus BG"),
    CAM_SCANNER("CamScanner"),
    QR_CODE("QR Code"),
    QUOTE_MAKER("Quote 9:16"),
    WATERMARK("Watermark"),
    AUDIO_EXTRACT("Audio")
}

enum class StickerShape(val label: String) {
    CIRCLE("Bulat"),
    ROUNDED("Membulat"),
    POLAROID("Polaroid"),
    SQUARE("Kotak")
}

data class StickerConfig(
    val shape: StickerShape = StickerShape.ROUNDED,
    val whiteBorder: Boolean = true,
    val borderWidthPx: Int = 14,
    val topText: String = "",
    val bottomText: String = ""
)

enum class BgRemoveEngine(val label: String) {
    AUTO_MLKIT("Otomatis AI"),
    COLOR_CHROMA("Warna Latar")
}

enum class BgFillPreset(val label: String, val colorHex: Long?) {
    TRANSPARENT("Transparan", null),
    WHITE("Putih", 0xFFFFFFFF),
    BLACK("Hitam", 0xFF0F172A),
    EMERALD("Zamrud", 0xFF059669),
    CREAM("Krem", 0xFFFFFBEB),
    SKY("Biru Langit", 0xFFE0F2FE)
}

enum class ScanFilter(val label: String) {
    MAGIC("Tajam"),
    BW("Hitam Putih"),
    GRAYSCALE("Abu-abu"),
    ORIGINAL("Asli")
}

data class ScanPdfResult(
    val savedUri: Uri,
    val fileName: String,
    val pageCount: Int,
    val sizeBytes: Long
)

data class ScanSaveResult(
    val pages: List<ToolProcessedResult>,
    val pdfResult: ScanPdfResult? = null
)

enum class QrTheme(
    val label: String,
    val fgColorHex: Long,
    val bgColorHex: Long,
    val cardBgHex: Long,
    val accentHex: Long,
    val subtitleHex: Long
) {
    CLASSIC("Klasik", 0xFF111827, 0xFFFFFFFF, 0xFFFFFFFF, 0xFF0F172A, 0xFF475569),
    EMERALD("Zamrud", 0xFF064E3B, 0xFFFFFFFF, 0xFFECFDF5, 0xFF065F46, 0xFF047857),
    OCEAN("Samudra", 0xFF0C4A6E, 0xFFFFFFFF, 0xFFF0F9FF, 0xFF075985, 0xFF0369A1),
    SUNSET("Senja", 0xFF7C2D12, 0xFFFFFFFF, 0xFFFFF7ED, 0xFF9A3412, 0xFFC2410C),
    DARK("Gelap", 0xFFF8FAFC, 0xFF0F172A, 0xFF1E293B, 0xFFF8FAFC, 0xFFCBD5E1)
}

enum class QuoteTheme(
    val label: String,
    val startColorHex: Long,
    val endColorHex: Long,
    val textColorHex: Long,
    val accentColorHex: Long
) {
    EMERALD("Zamrud", 0xFF064E3B, 0xFF0D9488, 0xFFFFFFFF, 0xFFA7F3D0),
    SUNSET("Senja", 0xFF7C2D12, 0xFFDB2777, 0xFFFFFFFF, 0xFFFDE68A),
    OCEAN("Samudra", 0xFF0F172A, 0xFF0284C7, 0xFFFFFFFF, 0xFFBAE6FD),
    MIDNIGHT("Malam", 0xFF111827, 0xFF312E81, 0xFFFFFFFF, 0xFFC7D2FE),
    CREAM("Krem", 0xFFFFFBEB, 0xFFFDE68A, 0xFF1C1917, 0xFF92400E),
    BERRY("Berry", 0xFF4C1D95, 0xFFBE185D, 0xFFFFFFFF, 0xFFFBCFE8)
}

enum class QuoteAlign(val label: String) {
    CENTER("Tengah"),
    START("Kiri")
}

enum class QuoteFontSize(val label: String, val sizeSp: Float) {
    SMALL("Kecil", 44f),
    MEDIUM("Sedang", 58f),
    LARGE("Besar", 72f)
}

enum class WatermarkPosition(val label: String) {
    BOTTOM_END("Kanan Bawah"),
    BOTTOM_START("Kiri Bawah"),
    TOP_END("Kanan Atas"),
    TOP_START("Kiri Atas"),
    CENTER("Tengah"),
    TILE("Pola")
}

enum class WatermarkSize(val label: String, val fractionOfWidth: Float) {
    SMALL("Kecil", 0.036f),
    MEDIUM("Sedang", 0.052f),
    LARGE("Besar", 0.070f)
}

data class WatermarkConfig(
    val text: String = "",
    val position: WatermarkPosition = WatermarkPosition.BOTTOM_END,
    val size: WatermarkSize = WatermarkSize.MEDIUM,
    val opacity: Float = 0.85f,
    val isLightText: Boolean = true,
    val showBackdrop: Boolean = true
)

data class AudioExtractResult(
    val savedRecordId: Long,
    val savedUri: Uri,
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationMs: Long
)
