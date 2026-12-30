package com.example.data.media

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Matrix
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.media.MediaMuxer
import android.net.Uri
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.OpenableColumns
import androidx.annotation.OptIn
import androidx.exifinterface.media.ExifInterface
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.effect.Presentation
import androidx.media3.transformer.Composition
import androidx.media3.transformer.DefaultEncoderFactory
import androidx.media3.transformer.EditedMediaItem
import androidx.media3.transformer.Effects
import androidx.media3.transformer.ExportException
import androidx.media3.transformer.ExportResult
import androidx.media3.transformer.ProgressHolder
import androidx.media3.transformer.Transformer
import androidx.media3.transformer.VideoEncoderSettings
import com.example.data.model.BgFillPreset
import com.example.data.model.BgRemoveEngine
import com.example.data.model.MediaDetailInfo
import com.example.data.model.MediaType
import com.example.data.model.PhotoCropRatio
import com.example.data.model.PhotoFormat
import com.example.data.model.PhotoResolutionPreset
import com.example.data.model.QrTheme
import com.example.data.model.QuoteAlign
import com.example.data.model.QuoteFontSize
import com.example.data.model.QuoteTheme
import com.example.data.model.ScanFilter
import com.example.data.model.SelectedToolMedia
import com.example.data.model.StickerConfig
import com.example.data.model.ToolMode
import com.example.data.model.VideoFormat
import com.example.data.model.VideoQualityPreset
import com.example.data.model.ViewerPayload
import com.example.data.model.WatermarkConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.nio.ByteBuffer
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.coroutines.resume
import kotlin.math.max
import kotlin.math.roundToInt

class MediaProcessor(
    private val context: Context,
    private val mediaStoreHelper: MediaStoreHelper
) {
    suspend fun inspectMedia(uri: Uri): Result<SelectedToolMedia> = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            val mime = resolver.getType(uri) ?: "image/jpeg"
            val mediaType = if (mime.startsWith("video/", ignoreCase = true)) {
                MediaType.VIDEO
            } else {
                MediaType.PHOTO
            }

            var displayName = if (mediaType == MediaType.VIDEO) "video.mp4" else "foto.jpg"
            var sizeBytes = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)
                ?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                        if (nameIdx >= 0 && !cursor.isNull(nameIdx)) displayName = cursor.getString(nameIdx)
                        if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) sizeBytes = cursor.getLong(sizeIdx)
                    }
                }

            if (sizeBytes <= 0L) {
                sizeBytes = runCatching {
                    resolver.openAssetFileDescriptor(uri, "r")?.use { it.length.coerceAtLeast(0L) } ?: 0L
                }.getOrDefault(0L)
            }

            var width = 0
            var height = 0
            var durationMs = 0L

            if (mediaType == MediaType.PHOTO) {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                width = bounds.outWidth.coerceAtLeast(0)
                height = bounds.outHeight.coerceAtLeast(0)
            } else {
                val retriever = MediaMetadataRetriever()
                runCatching {
                    retriever.setDataSource(context, uri)
                    width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                        ?.toIntOrNull() ?: 0
                    height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                        ?.toIntOrNull() ?: 0
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                }
                runCatching { retriever.release() }
            }

            SelectedToolMedia(
                uri = uri,
                fileName = displayName,
                mimeType = mime,
                mediaType = mediaType,
                sizeBytes = sizeBytes,
                width = width,
                height = height,
                durationMs = durationMs
            )
        }
    }

    suspend fun readMediaDetail(payload: ViewerPayload): MediaDetailInfo = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        var width = 0
        var height = 0
        var durationMs = 0L
        var bitrateBps = 0
        var cameraModel: String? = null
        var dateTaken: String? = null
        var orientationLabel: String? = null

        if (payload.mediaType == MediaType.PHOTO) {
            runCatching {
                val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                resolver.openInputStream(payload.uri)?.use { stream ->
                    BitmapFactory.decodeStream(stream, null, bounds)
                }
                width = bounds.outWidth.coerceAtLeast(0)
                height = bounds.outHeight.coerceAtLeast(0)
            }
            runCatching {
                resolver.openInputStream(payload.uri)?.use { stream ->
                    val exif = ExifInterface(stream)
                    val make = exif.getAttribute(ExifInterface.TAG_MAKE)?.trim().orEmpty()
                    val model = exif.getAttribute(ExifInterface.TAG_MODEL)?.trim().orEmpty()
                    cameraModel = when {
                        make.isNotEmpty() && model.isNotEmpty() && !model.startsWith(make, ignoreCase = true) ->
                            "$make $model"
                        model.isNotEmpty() -> model
                        make.isNotEmpty() -> make
                        else -> null
                    }
                    dateTaken = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                        ?: exif.getAttribute(ExifInterface.TAG_DATETIME)
                    orientationLabel = when (
                        exif.getAttributeInt(ExifInterface.TAG_ORIENTATION, ExifInterface.ORIENTATION_NORMAL)
                    ) {
                        ExifInterface.ORIENTATION_ROTATE_90 -> "Diputar 90°"
                        ExifInterface.ORIENTATION_ROTATE_180 -> "Diputar 180°"
                        ExifInterface.ORIENTATION_ROTATE_270 -> "Diputar 270°"
                        ExifInterface.ORIENTATION_NORMAL -> "Normal"
                        else -> null
                    }
                }
            }
        } else {
            val retriever = MediaMetadataRetriever()
            runCatching {
                retriever.setDataSource(context, payload.uri)
                width = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)
                    ?.toIntOrNull() ?: 0
                height = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)
                    ?.toIntOrNull() ?: 0
                durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull() ?: 0L
                bitrateBps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                    ?.toIntOrNull() ?: 0
            }
            runCatching { retriever.release() }
        }

        MediaDetailInfo(
            fileName = payload.fileName,
            mimeType = payload.mimeType,
            mediaType = payload.mediaType,
            sizeBytes = payload.sizeBytes,
            width = width,
            height = height,
            durationMs = durationMs,
            bitrateBps = bitrateBps,
            timestamp = payload.timestamp,
            sourceLabel = payload.sourceLabel,
            uriString = payload.uri.toString(),
            cameraModel = cameraModel,
            dateTaken = dateTaken,
            orientationLabel = orientationLabel
        )
    }

    suspend fun estimatePhotoSizeBytes(
        uri: Uri,
        quality: Int,
        resolutionPreset: PhotoResolutionPreset,
        format: PhotoFormat,
        targetSizeBytes: Long? = null,
        cropRatio: PhotoCropRatio = PhotoCropRatio.ORIGINAL,
        extraRotateDegrees: Int = 0,
        flipHorizontal: Boolean = false
    ): Long = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = MediaProProcessor.decodeTransformBitmap(
                context = context,
                uri = uri,
                maxDimensionPx = resolutionPreset.maxDimensionPx,
                cropRatio = cropRatio,
                extraRotateDegrees = extraRotateDegrees,
                flipHorizontal = flipHorizontal
            ) ?: return@runCatching 0L
            try {
                MediaProProcessor.compressBitmapToBytes(
                    sourceBitmap = bitmap,
                    format = format,
                    quality = quality,
                    targetBytes = targetSizeBytes
                ).size.toLong()
            } finally {
                bitmap.recycle()
            }
        }.getOrDefault(0L)
    }

    suspend fun processPhoto(
        source: SelectedToolMedia,
        mode: ToolMode,
        quality: Int,
        resolutionPreset: PhotoResolutionPreset,
        targetFormat: PhotoFormat,
        targetSizeBytes: Long? = null,
        cropRatio: PhotoCropRatio = PhotoCropRatio.ORIGINAL,
        extraRotateDegrees: Int = 0,
        flipHorizontal: Boolean = false,
        stripExif: Boolean = true
    ): Result<MediaStoreHelper.SaveResult> = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = MediaProProcessor.decodeTransformBitmap(
                context = context,
                uri = source.uri,
                maxDimensionPx = resolutionPreset.maxDimensionPx,
                cropRatio = cropRatio,
                extraRotateDegrees = extraRotateDegrees,
                flipHorizontal = flipHorizontal
            ) ?: error("Gagal membuka file foto. Format mungkin tidak didukung.")
            try {
                val rawBytes = MediaProProcessor.compressBitmapToBytes(
                    sourceBitmap = bitmap,
                    format = targetFormat,
                    quality = quality,
                    targetBytes = targetSizeBytes
                )
                if (rawBytes.isEmpty()) error("Gagal mengompres/mengonversi foto.")
                val finalBytes = MediaProProcessor.applyExifPreference(
                    context = context,
                    sourceUri = source.uri,
                    encodedBytes = rawBytes,
                    format = targetFormat,
                    stripExif = stripExif
                )

                val prefix = when (mode) {
                    ToolMode.COMPRESS -> "CMP"
                    ToolMode.CONVERT -> "CNV"
                    ToolMode.EDIT_SPLIT -> "EDT"
                }
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val fileName = "${prefix}_StatusKu_$timestamp.${targetFormat.extension}"

                mediaStoreHelper.writeStreamToGallery(
                    inputStream = ByteArrayInputStream(finalBytes),
                    rawFileName = fileName,
                    mimeType = targetFormat.mimeType,
                    mediaType = MediaType.PHOTO
                )
            } finally {
                bitmap.recycle()
            }
        }
    }

    suspend fun splitVideo(
        source: SelectedToolMedia,
        segmentDurationMs: Long = 30_000L,
        onProgress: (progress: Float, currentPart: Int, totalParts: Int) -> Unit
    ): Result<List<MediaStoreHelper.SaveResult>> {
        return MediaProProcessor.splitVideoIntoSegments(
            context = context,
            mediaStoreHelper = mediaStoreHelper,
            source = source,
            segmentDurationMs = segmentDurationMs,
            onProgress = onProgress
        )
    }

    suspend fun processVideo(
        source: SelectedToolMedia,
        mode: ToolMode,
        qualityPreset: VideoQualityPreset,
        targetFormat: VideoFormat,
        targetSizeBytes: Long? = null,
        onProgress: (Float) -> Unit
    ): Result<MediaStoreHelper.SaveResult> {
        // For WEBM and 3GP container conversion, use native Android MediaMuxer directly
        if (mode == ToolMode.CONVERT && (targetFormat == VideoFormat.WEBM || targetFormat == VideoFormat.THREE_GPP)) {
            return remuxVideoWithMediaMuxer(source, targetFormat, onProgress)
        }
        return transcodeVideoWithMedia3(source, mode, qualityPreset, targetFormat, targetSizeBytes, onProgress)
    }

    @OptIn(UnstableApi::class)
    private suspend fun transcodeVideoWithMedia3(
        source: SelectedToolMedia,
        mode: ToolMode,
        qualityPreset: VideoQualityPreset,
        targetFormat: VideoFormat,
        targetSizeBytes: Long?,
        onProgress: (Float) -> Unit
    ): Result<MediaStoreHelper.SaveResult> = withContext(Dispatchers.Main) {
        val tempFile = File(
            context.cacheDir,
            "processed_${System.currentTimeMillis()}.${targetFormat.extension}"
        )

        val videoMime = when {
            mode == ToolMode.CONVERT && targetFormat == VideoFormat.MP4_HEVC -> MimeTypes.VIDEO_H265
            else -> MimeTypes.VIDEO_H264
        }

        val targetBitrate = when {
            mode == ToolMode.COMPRESS && targetSizeBytes != null && targetSizeBytes > 0L ->
                MediaProProcessor.computeTargetVideoBitrate(targetSizeBytes, source.durationMs)
            mode == ToolMode.COMPRESS -> qualityPreset.bitrateBps
            else -> VideoQualityPreset.HIGH.bitrateBps
        }

        val encoderFactory = DefaultEncoderFactory.Builder(context)
            .setRequestedVideoEncoderSettings(
                VideoEncoderSettings.Builder()
                    .setBitrate(targetBitrate)
                    .build()
            )
            .build()

        val effects = if (mode == ToolMode.COMPRESS && targetSizeBytes == null && qualityPreset.maxHeight != null) {
            Effects(
                /* audioProcessors = */ emptyList(),
                /* videoEffects = */ listOf(Presentation.createForHeight(qualityPreset.maxHeight))
            )
        } else if (mode == ToolMode.COMPRESS && targetSizeBytes != null) {
            Effects(
                /* audioProcessors = */ emptyList(),
                /* videoEffects = */ listOf(Presentation.createForHeight(720))
            )
        } else {
            Effects.EMPTY
        }

        val editedMediaItem = EditedMediaItem.Builder(MediaItem.fromUri(source.uri))
            .setEffects(effects)
            .build()

        val mainHandler = Handler(Looper.getMainLooper())
        var transformerRef: Transformer? = null
        var progressRunnable: Runnable? = null

        val exportOutcome: Result<Unit> = suspendCancellableCoroutine { cont ->
            val listener = object : Transformer.Listener {
                override fun onCompleted(composition: Composition, exportResult: ExportResult) {
                    progressRunnable?.let { mainHandler.removeCallbacks(it) }
                    onProgress(1f)
                    if (cont.isActive) cont.resume(Result.success(Unit))
                }

                override fun onError(
                    composition: Composition,
                    exportResult: ExportResult,
                    exportException: ExportException
                ) {
                    progressRunnable?.let { mainHandler.removeCallbacks(it) }
                    val friendlyMsg = when {
                        videoMime == MimeTypes.VIDEO_H265 ->
                            "Perangkat ini tidak mendukung encoding video HEVC (H.265). Pilih format MP4 (H.264)."
                        else ->
                            exportException.localizedMessage ?: "Gagal memproses video."
                    }
                    if (cont.isActive) cont.resume(Result.failure(IllegalStateException(friendlyMsg, exportException)))
                }
            }

            val transformer = Transformer.Builder(context)
                .setVideoMimeType(videoMime)
                .setAudioMimeType(MimeTypes.AUDIO_AAC)
                .setEncoderFactory(encoderFactory)
                .addListener(listener)
                .build()

            transformerRef = transformer

            val progressHolder = ProgressHolder()
            val poller = object : Runnable {
                override fun run() {
                    val state = transformer.getProgress(progressHolder)
                    if (state == Transformer.PROGRESS_STATE_AVAILABLE) {
                        onProgress((progressHolder.progress / 100f).coerceIn(0f, 0.99f))
                    }
                    if (cont.isActive) {
                        mainHandler.postDelayed(this, 200L)
                    }
                }
            }
            progressRunnable = poller

            try {
                transformer.start(editedMediaItem, tempFile.absolutePath)
                mainHandler.post(poller)
            } catch (e: Exception) {
                if (cont.isActive) cont.resume(Result.failure(e))
            }

            cont.invokeOnCancellation {
                mainHandler.post {
                    progressRunnable?.let { mainHandler.removeCallbacks(it) }
                    runCatching { transformerRef?.cancel() }
                    runCatching { tempFile.delete() }
                }
            }
        }

        if (exportOutcome.isFailure) {
            runCatching { tempFile.delete() }
            return@withContext Result.failure(
                exportOutcome.exceptionOrNull() ?: IllegalStateException("Gagal memproses video.")
            )
        }

        withContext(Dispatchers.IO) {
            try {
                if (!tempFile.exists() || tempFile.length() == 0L) {
                    error("File hasil video kosong.")
                }
                val prefix = if (mode == ToolMode.COMPRESS) "CMP" else "CNV"
                val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
                val fileName = "${prefix}_StatusKu_$timestamp.${targetFormat.extension}"
                val saved = tempFile.inputStream().use { input ->
                    mediaStoreHelper.writeStreamToGallery(
                        inputStream = input,
                        rawFileName = fileName,
                        mimeType = targetFormat.mimeType,
                        mediaType = MediaType.VIDEO
                    )
                }
                Result.success(saved)
            } catch (e: Exception) {
                Result.failure(e)
            } finally {
                runCatching { tempFile.delete() }
            }
        }
    }

    private suspend fun remuxVideoWithMediaMuxer(
        source: SelectedToolMedia,
        targetFormat: VideoFormat,
        onProgress: (Float) -> Unit
    ): Result<MediaStoreHelper.SaveResult> = withContext(Dispatchers.IO) {
        val tempFile = File(
            context.cacheDir,
            "remux_${System.currentTimeMillis()}.${targetFormat.extension}"
        )
        val outputFormat = when (targetFormat) {
            VideoFormat.WEBM -> MediaMuxer.OutputFormat.MUXER_OUTPUT_WEBM
            VideoFormat.THREE_GPP -> MediaMuxer.OutputFormat.MUXER_OUTPUT_3GPP
            else -> MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4
        }

        val extractor = MediaExtractor()
        var muxer: MediaMuxer? = null

        try {
            extractor.setDataSource(context, source.uri, null)
            muxer = MediaMuxer(tempFile.absolutePath, outputFormat)

            val trackMap = mutableMapOf<Int, Int>()
            val supportedVideoMimes = when (targetFormat) {
                VideoFormat.WEBM -> setOf("video/x-vnd.on2.vp8", "video/x-vnd.on2.vp9")
                VideoFormat.THREE_GPP -> setOf("video/3gpp", "video/mp4v-es", "video/avc")
                else -> setOf("video/avc", "video/hevc")
            }
            val supportedAudioMimes = when (targetFormat) {
                VideoFormat.WEBM -> setOf("audio/vorbis", "audio/opus")
                VideoFormat.THREE_GPP -> setOf("audio/3gpp", "audio/amr-wb", "audio/mp4a-latm")
                else -> setOf("audio/mp4a-latm")
            }

            var hasVideo = false
            for (i in 0 until extractor.trackCount) {
                val format = extractor.getTrackFormat(i)
                val mime = format.getString(MediaFormat.KEY_MIME)?.lowercase(Locale.ROOT).orEmpty()
                if (mime in supportedVideoMimes) {
                    extractor.selectTrack(i)
                    trackMap[i] = muxer.addTrack(format)
                    hasVideo = true
                } else if (mime in supportedAudioMimes) {
                    extractor.selectTrack(i)
                    trackMap[i] = muxer.addTrack(format)
                }
            }

            if (!hasVideo) {
                val msg = if (targetFormat == VideoFormat.WEBM) {
                    "Kontainer WEBM hanya mendukung codec VP8/VP9. Video sumber menggunakan H.264/HEVC — silakan pilih MP4 (H.264) atau MP4 (HEVC)."
                } else {
                    "Codec video sumber tidak kompatibel dengan kontainer ${targetFormat.label}. Pilih MP4 (H.264)."
                }
                return@withContext Result.failure(IllegalStateException(msg))
            }

            muxer.start()
            val buffer = ByteBuffer.allocate(1024 * 1024)
            val bufferInfo = android.media.MediaCodec.BufferInfo()
            val totalDurationUs = (source.durationMs * 1000L).coerceAtLeast(1L)

            while (true) {
                val sampleSize = extractor.readSampleData(buffer, 0)
                if (sampleSize < 0) break
                val trackIndex = extractor.sampleTrackIndex
                val muxerTrack = trackMap[trackIndex]
                if (muxerTrack != null) {
                    bufferInfo.offset = 0
                    bufferInfo.size = sampleSize
                    bufferInfo.presentationTimeUs = extractor.sampleTime
                    bufferInfo.flags = extractor.sampleFlags
                    muxer.writeSampleData(muxerTrack, buffer, bufferInfo)
                    onProgress((bufferInfo.presentationTimeUs.toFloat() / totalDurationUs.toFloat()).coerceIn(0f, 0.99f))
                }
                extractor.advance()
            }

            muxer.stop()
            muxer.release()
            muxer = null
            extractor.release()
            onProgress(1f)

            val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.US).format(Date())
            val fileName = "CNV_StatusKu_$timestamp.${targetFormat.extension}"
            val saved = tempFile.inputStream().use { input ->
                mediaStoreHelper.writeStreamToGallery(
                    inputStream = input,
                    rawFileName = fileName,
                    mimeType = targetFormat.mimeType,
                    mediaType = MediaType.VIDEO
                )
            }
            Result.success(saved)
        } catch (e: Exception) {
            Result.failure(
                IllegalStateException(
                    "Gagal mengonversi ke ${targetFormat.label}. Codec sumber mungkin tidak didukung pada perangkat ini.",
                    e
                )
            )
        } finally {
            runCatching { muxer?.release() }
            runCatching { extractor.release() }
            runCatching { tempFile.delete() }
        }
    }

    suspend fun renderQuote(
        quoteText: String,
        author: String,
        theme: QuoteTheme,
        align: QuoteAlign,
        fontSize: QuoteFontSize
    ): Result<MediaStoreHelper.SaveResult> {
        return StudioMediaProcessor.renderQuoteToGallery(
            mediaStoreHelper = mediaStoreHelper,
            quoteText = quoteText,
            author = author,
            theme = theme,
            align = align,
            fontSize = fontSize
        )
    }

    suspend fun applyWatermark(
        sourceUri: Uri,
        config: WatermarkConfig
    ): Result<MediaStoreHelper.SaveResult> {
        return StudioMediaProcessor.applyWatermarkToGallery(
            context = context,
            mediaStoreHelper = mediaStoreHelper,
            sourceUri = sourceUri,
            config = config
        )
    }

    suspend fun extractAudio(
        source: SelectedToolMedia,
        onProgress: (Float) -> Unit
    ): Result<MediaStoreHelper.SaveResult> {
        return StudioMediaProcessor.extractAudioFromVideo(
            context = context,
            mediaStoreHelper = mediaStoreHelper,
            source = source,
            onProgress = onProgress
        )
    }

    suspend fun renderQrCode(
        rawLink: String,
        label: String,
        theme: QrTheme,
        includeCardFrame: Boolean
    ): Result<MediaStoreHelper.SaveResult> {
        return QrCodeGenerator.renderQrToGallery(
            mediaStoreHelper = mediaStoreHelper,
            rawLink = rawLink,
            label = label,
            theme = theme,
            includeCardFrame = includeCardFrame
        )
    }

    suspend fun createSticker(
        sourceUri: Uri,
        config: StickerConfig
    ): Result<MediaStoreHelper.SaveResult> {
        return StickerMakerEngine.createStickerToGallery(
            context = context,
            mediaStoreHelper = mediaStoreHelper,
            sourceUri = sourceUri,
            config = config
        )
    }

    suspend fun renderStickerPreview(
        sourceUri: Uri,
        config: StickerConfig
    ): Result<Bitmap> = runCatching {
        StickerMakerEngine.renderStickerBitmap(context, sourceUri, config)
    }

    suspend fun removeBackgroundBitmap(
        sourceUri: Uri,
        engine: BgRemoveEngine,
        tolerance: Int
    ): Result<Bitmap> {
        return BackgroundRemoverEngine.removeBackground(
            context = context,
            sourceUri = sourceUri,
            engine = engine,
            tolerance = tolerance
        )
    }

    suspend fun saveBackgroundCutout(
        cutout: Bitmap,
        fillPreset: BgFillPreset
    ): Result<MediaStoreHelper.SaveResult> {
        return BackgroundRemoverEngine.saveCutoutToGallery(
            mediaStoreHelper = mediaStoreHelper,
            cutout = cutout,
            fillPreset = fillPreset
        )
    }

    suspend fun renderScanPreview(
        sourceUri: Uri,
        filter: ScanFilter,
        rotationDeg: Int
    ): Bitmap? {
        return CamScannerEngine.renderPreviewBitmap(context, sourceUri, filter, rotationDeg)
    }

    suspend fun processScanPages(
        sourceUris: List<Uri>,
        filter: ScanFilter,
        rotationDeg: Int,
        exportPdf: Boolean,
        onProgress: (done: Int, total: Int) -> Unit
    ): Result<Pair<List<MediaStoreHelper.SaveResult>, MediaStoreHelper.SaveResult?>> = runCatching {
        CamScannerEngine.processAndSavePages(
            context = context,
            mediaStoreHelper = mediaStoreHelper,
            sourceUris = sourceUris,
            filter = filter,
            rotationDeg = rotationDeg,
            exportPdf = exportPdf,
            onProgress = onProgress
        )
    }

    suspend fun persistMlKitScan(
        pageUris: List<Uri>,
        pdfUri: Uri?
    ): Result<Pair<List<MediaStoreHelper.SaveResult>, MediaStoreHelper.SaveResult?>> = runCatching {
        CamScannerEngine.persistMlKitScan(
            context = context,
            mediaStoreHelper = mediaStoreHelper,
            pageUris = pageUris,
            pdfUri = pdfUri
        )
    }
}
