package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.transformer.Composition
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import com.example.data.model.MediaType
import com.example.data.model.PhotoCropRatio
import com.example.data.model.PhotoFormat
import com.example.data.model.SelectedToolMedia
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.roundToInt

/**
 * Pure Kotlin/Android helper for Tahap 3 pro media operations:
 * - Photo rotation, horizontal flip, aspect-ratio center crop, and EXIF stripping/copying
 * - Iterative target-size photo compression (quality binary search + progressive downscale)
 * - Video target-size bitrate calculation
 * - Video splitting into 30-second WhatsApp Status segments via Media3 Transformer
 */
object MediaProProcessor {

    private const val AUDIO_RESERVE_BPS = 96_000.0
    private const val MIN_VIDEO_BITRATE_BPS = 250_000
    private const val MAX_VIDEO_BITRATE_BPS = 8_000_000
    private const val MIN_TRAILING_SEGMENT_MS = 500L

    fun resolveCompressFormat(format: PhotoFormat): Bitmap.CompressFormat {
        return when (format) {
            PhotoFormat.JPG -> Bitmap.CompressFormat.JPEG
            PhotoFormat.PNG -> Bitmap.CompressFormat.PNG
            PhotoFormat.WEBP -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    Bitmap.CompressFormat.WEBP_LOSSY
                } else {
                    @Suppress("DEPRECATION")
                    Bitmap.CompressFormat.WEBP
                }
            }
        }
    }

    fun computeTargetVideoBitrate(targetBytes: Long, durationMs: Long): Int {
        if (targetBytes <= 0L || durationMs <= 0L) return 2_500_000
        val durationSeconds = (durationMs / 1000.0).coerceAtLeast(1.0)
        // Reserve ~10% headroom for MP4 container overhead and bitrate spikes
        val totalBps = (targetBytes.toDouble() * 8.0 * 0.90) / durationSeconds
        val videoBps = (totalBps - AUDIO_RESERVE_BPS).roundToInt()
        return videoBps.coerceIn(MIN_VIDEO_BITRATE_BPS, MAX_VIDEO_BITRATE_BPS)
    }

    fun estimateSegmentCount(durationMs: Long, segmentDurationMs: Long = 30_000L): Int {
        if (durationMs <= 0L || segmentDurationMs <= 0L) return 0
        if (durationMs <= segmentDurationMs) return 1
        val full = durationMs / segmentDurationMs
        val rem = durationMs % segmentDurationMs
        return (full + if (rem >= MIN_TRAILING_SEGMENT_MS) 1 else 0).toInt()
    }

    fun decodeTransformBitmap(
        context: Context,
        uri: Uri,
        maxDimensionPx: Int? = null,
        cropRatio: PhotoCropRatio = PhotoCropRatio.ORIGINAL,
        extraRotateDegrees: Int = 0,
        flipHorizontal: Boolean = false
    ): Bitmap? {
        val resolver = context.contentResolver

        val exifRotation = runCatching {
            resolver.openInputStream(uri)?.use { stream ->
                val exif = ExifInterface(stream)
                when (exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> 90f
                    ExifInterface.ORIENTATION_ROTATE_180 -> 180f
                    ExifInterface.ORIENTATION_ROTATE_270 -> 270f
                    else -> 0f
                }
            } ?: 0f
        }.getOrDefault(0f)

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, bounds)
        }
        val origMax = max(bounds.outWidth, bounds.outHeight)
        val cap = maxDimensionPx ?: 4096
        var sampleSize = 1
        while (origMax / sampleSize > cap * 2) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
        val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
            BitmapFactory.decodeStream(stream, null, decodeOpts)
        } ?: return null

        val totalRotation = ((exifRotation + extraRotateDegrees) % 360f + 360f) % 360f
        val transformed = if (totalRotation != 0f || flipHorizontal) {
            val matrix = Matrix().apply {
                if (totalRotation != 0f) postRotate(totalRotation)
                if (flipHorizontal) postScale(-1f, 1f)
            }
            val result = Bitmap.createBitmap(rawBitmap, 0, 0, rawBitmap.width, rawBitmap.height, matrix, true)
            if (result != rawBitmap) rawBitmap.recycle()
            result
        } else {
            rawBitmap
        }

        val cropped = applyCenterCrop(transformed, cropRatio)
        if (maxDimensionPx == null) return cropped

        val currentMax = max(cropped.width, cropped.height)
        if (currentMax <= maxDimensionPx) return cropped

        val ratio = maxDimensionPx.toFloat() / currentMax.toFloat()
        val newW = (cropped.width * ratio).roundToInt().coerceAtLeast(1)
        val newH = (cropped.height * ratio).roundToInt().coerceAtLeast(1)
        val scaled = Bitmap.createScaledBitmap(cropped, newW, newH, true)
        if (scaled != cropped) cropped.recycle()
        return scaled
    }

    private fun applyCenterCrop(source: Bitmap, cropRatio: PhotoCropRatio): Bitmap {
        val ratioW = cropRatio.ratioW ?: return source
        val ratioH = cropRatio.ratioH ?: return source
        val targetAspect = ratioW / ratioH
        val srcW = source.width
        val srcH = source.height
        if (srcW <= 0 || srcH <= 0) return source
        val srcAspect = srcW.toFloat() / srcH.toFloat()

        val cropW: Int
        val cropH: Int
        if (srcAspect > targetAspect) {
            cropH = srcH
            cropW = (srcH * targetAspect).roundToInt().coerceIn(1, srcW)
        } else {
            cropW = srcW
            cropH = (srcW / targetAspect).roundToInt().coerceIn(1, srcH)
        }

        if (cropW == srcW && cropH == srcH) return source
        val offsetX = ((srcW - cropW) / 2).coerceAtLeast(0)
        val offsetY = ((srcH - cropH) / 2).coerceAtLeast(0)
        val cropped = Bitmap.createBitmap(source, offsetX, offsetY, cropW, cropH)
        if (cropped != source) source.recycle()
        return cropped
    }

    /**
     * Compresses [sourceBitmap] to fit within [targetBytes] using binary search on quality,
     * falling back to progressive dimension scaling if quality alone cannot reach the budget.
     * Note: caller retains ownership of [sourceBitmap] only if it differs; to keep memory safe,
     * this method does NOT recycle [sourceBitmap] (only internal scaled copies).
     */
    fun compressBitmapToBytes(
        sourceBitmap: Bitmap,
        format: PhotoFormat,
        quality: Int,
        targetBytes: Long?
    ): ByteArray {
        val compressFormat = resolveCompressFormat(format)
        if (targetBytes == null || targetBytes <= 0L || !format.supportsQuality) {
            val baos = ByteArrayOutputStream()
            val q = if (format.supportsQuality) quality.coerceIn(10, 100) else 100
            sourceBitmap.compress(compressFormat, q, baos)
            return baos.toByteArray()
        }

        // First try binary search at original transformed dimensions
        val directBest = binarySearchQuality(sourceBitmap, compressFormat, targetBytes)
        if (directBest.size.toLong() <= targetBytes) return directBest

        // Progressively scale down dimensions until we fit or reach minimum readable size
        val maxSideSteps = listOf(1920, 1440, 1080, 800, 640, 480)
        var bestBytes = directBest
        val origMax = max(sourceBitmap.width, sourceBitmap.height)

        for (step in maxSideSteps) {
            if (origMax <= step) continue
            val ratio = step.toFloat() / origMax.toFloat()
            val w = (sourceBitmap.width * ratio).roundToInt().coerceAtLeast(1)
            val h = (sourceBitmap.height * ratio).roundToInt().coerceAtLeast(1)
            val scaled = Bitmap.createScaledBitmap(sourceBitmap, w, h, true)
            try {
                val candidate = binarySearchQuality(scaled, compressFormat, targetBytes)
                if (candidate.size < bestBytes.size) {
                    bestBytes = candidate
                }
                if (candidate.size.toLong() <= targetBytes) {
                    return candidate
                }
            } finally {
                if (scaled != sourceBitmap) scaled.recycle()
            }
        }
        return bestBytes
    }

    private fun binarySearchQuality(
        bitmap: Bitmap,
        compressFormat: Bitmap.CompressFormat,
        targetBytes: Long
    ): ByteArray {
        var low = 12
        var high = 95
        var bestUnder: ByteArray? = null
        var smallestAttempt: ByteArray? = null
        val baos = ByteArrayOutputStream()

        while (low <= high) {
            val mid = (low + high) / 2
            baos.reset()
            bitmap.compress(compressFormat, mid, baos)
            val data = baos.toByteArray()
            if (smallestAttempt == null || data.size < smallestAttempt.size) {
                smallestAttempt = data
            }
            if (data.size.toLong() <= targetBytes) {
                bestUnder = data
                low = mid + 1
            } else {
                high = mid - 1
            }
        }
        return bestUnder ?: smallestAttempt ?: ByteArray(0)
    }

    /**
     * When [stripExif] is false and the output format is JPEG, copies safe camera metadata
     * (excluding GPS location? Wait — if the user explicitly opts out of stripping EXIF, we
     * preserve common camera & timestamp tags via a temp file).
     * When [stripExif] is true, returns [bytes] unchanged because Bitmap.compress writes zero EXIF.
     */
    fun applyExifPreference(
        context: Context,
        sourceUri: Uri,
        encodedBytes: ByteArray,
        format: PhotoFormat,
        stripExif: Boolean
    ): ByteArray {
        if (stripExif || format != PhotoFormat.JPG) return encodedBytes
        val tempFile = File(context.cacheDir, "exif_tmp_${System.nanoTime()}.jpg")
        return try {
            tempFile.writeBytes(encodedBytes)
            val srcTags = mutableMapOf<String, String>()
            val tagsToCopy = listOf(
                ExifInterface.TAG_MAKE,
                ExifInterface.TAG_MODEL,
                ExifInterface.TAG_DATETIME,
                ExifInterface.TAG_DATETIME_ORIGINAL,
                ExifInterface.TAG_EXPOSURE_TIME,
                ExifInterface.TAG_F_NUMBER,
                ExifInterface.TAG_ISO_SPEED_RATINGS,
                ExifInterface.TAG_FOCAL_LENGTH,
                ExifInterface.TAG_WHITE_BALANCE,
                ExifInterface.TAG_GPS_LATITUDE,
                ExifInterface.TAG_GPS_LATITUDE_REF,
                ExifInterface.TAG_GPS_LONGITUDE,
                ExifInterface.TAG_GPS_LONGITUDE_REF
            )
            context.contentResolver.openInputStream(sourceUri)?.use { stream ->
                val srcExif = ExifInterface(stream)
                tagsToCopy.forEach { tag ->
                    srcExif.getAttribute(tag)?.let { value ->
                        srcTags[tag] = value
                    }
                }
            }
            if (srcTags.isNotEmpty()) {
                val dstExif = ExifInterface(tempFile.absolutePath)
                srcTags.forEach { (tag, value) -> dstExif.setAttribute(tag, value) }
                // Orientation is already baked into the pixels
                dstExif.setAttribute(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL.toString())
                dstExif.saveAttributes()
                tempFile.readBytes()
            } else {
                encodedBytes
            }
        } catch (_: Exception) {
            encodedBytes
        } finally {
            runCatching { tempFile.delete() }
        }
    }

    @OptIn(UnstableApi::class)
    suspend fun splitVideoIntoSegments(
        context: Context,
        mediaStoreHelper: MediaStoreHelper,
        source: SelectedToolMedia,
        segmentDurationMs: Long = 30_000L,
        onProgress: (progress: Float, currentPart: Int, totalParts: Int) -> Unit
    ): Result<List<MediaStoreHelper.SaveResult>> {
        val totalDuration = source.durationMs
        if (totalDuration <= segmentDurationMs) {
            return Result.failure(
                IllegalStateException("Durasi video sudah ≤ ${segmentDurationMs / 1000} detik. Tidak perlu dipotong.")
            )
        }

        val ranges = mutableListOf<Pair<Long, Long>>()
        var cursor = 0L
        while (cursor < totalDuration) {
            val end = (cursor + segmentDurationMs).coerceAtMost(totalDuration)
            if (end - cursor >= MIN_TRAILING_SEGMENT_MS) {
                ranges.add(cursor to end)
            }
            cursor += segmentDurationMs
        }

        if (ranges.isEmpty()) {
            return Result.failure(IllegalStateException("Tidak dapat menentukan segmen video."))
        }

        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
        val savedSegments = mutableListOf<MediaStoreHelper.SaveResult>()

        for ((index, range) in ranges.withIndex()) {
            val partNumber = index + 1
            val totalParts = ranges.size
            val tempFile = File(context.cacheDir, "split_${System.currentTimeMillis()}_p$partNumber.mp4")

            val exportResult = withContext(Dispatchers.Main) {
                val clipping = MediaItem.ClippingConfiguration.Builder()
                    .setStartPositionMs(range.first)
                    .setEndPositionMs(range.second)
                    .build()
                val mediaItem = MediaItem.Builder()
                    .setUri(source.uri)
                    .setClippingConfiguration(clipping)
                    .build()
                val editedItem = EditedMediaItem.Builder(mediaItem).build()

                val mainHandler = Handler(Looper.getMainLooper())
                var transformerRef: Transformer? = null
                var pollerRef: Runnable? = null

                suspendCancellableCoroutine<Result<Unit>> { cont ->
                    val listener = object : Transformer.Listener {
                        override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                            pollerRef?.let { mainHandler.removeCallbacks(it) }
                            val overall = (partNumber.toFloat() / totalParts.toFloat()).coerceIn(0f, 1f)
                            onProgress(overall, partNumber, totalParts)
                            if (cont.isActive) cont.resume(Result.success(Unit))
                        }

                        override fun onError(
                            composition: Composition,
                            exportResult: ExportResult,
                            exportException: ExportException
                        ) {
                            pollerRef?.let { mainHandler.removeCallbacks(it) }
                            if (cont.isActive) {
                                cont.resume(
                                    Result.failure(
                                        IllegalStateException(
                                            exportException.localizedMessage
                                                ?: "Gagal memotong bagian $partNumber.",
                                            exportException
                                        )
                                    )
                                )
                            }
                        }
                    }

                    val transformer = Transformer.Builder(context)
                        .setVideoMimeType(MimeTypes.VIDEO_H264)
                        .setAudioMimeType(MimeTypes.AUDIO_AAC)
                        .addListener(listener)
                        .build()
                    transformerRef = transformer

                    val holder = ProgressHolder()
                    val poller = object : Runnable {
                        override fun run() {
                            val state = transformer.getProgress(holder)
                            val partFrac = if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                                (holder.progress / 100f).coerceIn(0f, 0.99f)
                            } else 0f
                            val overall = ((index + partFrac) / totalParts.toFloat()).coerceIn(0f, 0.99f)
                            onProgress(overall, partNumber, totalParts)
                            if (cont.isActive) mainHandler.postDelayed(this, 200L)
                        }
                    }
                    pollerRef = poller

                    try {
                        transformer.start(editedItem, tempFile.absolutePath)
                        mainHandler.post(poller)
                    } catch (e: Exception) {
                        if (cont.isActive) cont.resume(Result.failure(e))
                    }

                    cont.invokeOnCancellation {
                        mainHandler.post {
                            pollerRef?.let { mainHandler.removeCallbacks(it) }
                            runCatching { transformerRef?.cancel() }
                            runCatching { tempFile.delete() }
                        }
                    }
                }
            }

            if (exportResult.isFailure) {
                runCatching { tempFile.delete() }
                return Result.failure(
                    exportResult.exceptionOrNull()
                        ?: IllegalStateException("Gagal memotong bagian $partNumber.")
                )
            }

            val saved = withContext(Dispatchers.IO) {
                try {
                    if (!tempFile.exists() || tempFile.length() == 0L) {
                        error("File hasil bagian $partNumber kosong.")
                    }
                    val fileName = "SPL_StatusKu_${timestamp}_part$partNumber.mp4"
                    tempFile.inputStream().use { input ->
                        mediaStoreHelper.writeStreamToGallery(
                            inputStream = input,
                            rawFileName = fileName,
                            mimeType = "video/mp4",
                            mediaType = MediaType.VIDEO
                        )
                    }
                } finally {
                    runCatching { tempFile.delete() }
                }
            }
            savedSegments.add(saved)
        }

        // Ensure final progress is reported
        val estCount = ceil(totalDuration.toDouble() / segmentDurationMs.toDouble()).toInt()
        onProgress(1f, savedSegments.size, max(savedSegments.size, estCount).coerceAtMost(savedSegments.size))
        return Result.success(savedSegments)
    }
}
