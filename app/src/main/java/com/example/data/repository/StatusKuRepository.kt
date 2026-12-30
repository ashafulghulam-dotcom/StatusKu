package com.example.data.repository

import android.graphics.Bitmap
import android.net.Uri
import com.example.data.db.LinkHistoryEntity
import com.example.data.db.SavedMediaEntity
import com.example.data.db.StatusKuDao
import com.example.data.media.MediaProcessor
import com.example.data.media.MediaStoreHelper
import com.example.data.model.AnalyzedMedia
import com.example.data.model.AudioExtractResult
import com.example.data.model.BatchToolResult
import com.example.data.model.BgFillPreset
import com.example.data.model.BgRemoveEngine
import com.example.data.model.MediaDetailInfo
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import com.example.data.model.PhotoCropRatio
import com.example.data.model.PhotoFormat
import com.example.data.model.PhotoResolutionPreset
import com.example.data.model.QrTheme
import com.example.data.model.QuoteAlign
import com.example.data.model.QuoteFontSize
import com.example.data.model.QuoteTheme
import com.example.data.model.ScanFilter
import com.example.data.model.ScanPdfResult
import com.example.data.model.ScanSaveResult
import com.example.data.model.SelectedToolMedia
import com.example.data.model.SplitVideoResult
import com.example.data.model.StatusItem
import com.example.data.model.StickerConfig
import com.example.data.model.ThemeMode
import com.example.data.model.ToolMode
import com.example.data.model.ToolProcessedResult
import com.example.data.model.VideoFormat
import com.example.data.model.VideoQualityPreset
import com.example.data.model.ViewerPayload
import com.example.data.model.WatermarkConfig
import com.example.data.model.WhatsAppVariant
import com.example.data.network.SocialMediaExtractor
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.AppSettings
import kotlinx.coroutines.flow.Flow

class StatusKuRepository(
    private val dao: StatusKuDao,
    private val prefs: AppPreferences,
    val mediaStoreHelper: MediaStoreHelper,
    private val mediaProcessor: MediaProcessor,
    private val extractor: SocialMediaExtractor
) {
    val settings: Flow<AppSettings> = prefs.settings
    val savedMedia: Flow<List<SavedMediaEntity>> = dao.observeSavedMedia()
    val savedOriginKeys: Flow<List<String>> = dao.observeSavedOriginKeys()
    val linkHistory: Flow<List<LinkHistoryEntity>> = dao.observeLinkHistory()

    suspend fun setThemeMode(mode: ThemeMode) = prefs.setThemeMode(mode)

    suspend fun setActiveVariant(variant: WhatsAppVariant) = prefs.setActiveVariant(variant)

    suspend fun persistAndSaveFolder(variant: WhatsAppVariant, uri: Uri) {
        mediaStoreHelper.persistTreePermission(uri)
        prefs.setWaTreeUri(variant, uri.toString())
    }

    suspend fun disconnectFolder(variant: WhatsAppVariant, currentUri: String?) {
        mediaStoreHelper.releaseTreePermission(currentUri)
        prefs.setWaTreeUri(variant, null)
    }

    suspend fun loadStatuses(
        treeUriString: String,
        variant: WhatsAppVariant,
        savedKeys: Set<String>
    ): List<StatusItem> {
        return mediaStoreHelper.loadStatuses(treeUriString, variant, savedKeys)
    }

    suspend fun saveStatusItem(item: StatusItem): Result<SavedMediaEntity> {
        val result = mediaStoreHelper.saveFromContentUri(
            sourceUri = item.uri,
            displayName = item.fileName,
            mimeType = item.mimeType,
            mediaType = item.mediaType
        )
        return result.map { saved ->
            val entity = SavedMediaEntity(
                savedUri = saved.savedUri.toString(),
                originKey = MediaStoreHelper.buildFileKey(item.variant, item.fileName),
                fileName = saved.fileName,
                mimeType = item.mimeType,
                mediaType = item.mediaType.name,
                source = item.variant.source.name,
                sizeBytes = saved.sizeBytes
            )
            val id = dao.insertSavedMedia(entity)
            entity.copy(id = id)
        }
    }

    suspend fun importSharedMedia(uri: Uri): Result<SavedMediaEntity> {
        val (mime, mediaType) = mediaStoreHelper.queryMimeAndType(uri)
        val displayName = mediaStoreHelper.queryDisplayName(uri)
        val result = mediaStoreHelper.saveFromContentUri(
            sourceUri = uri,
            displayName = displayName,
            mimeType = mime,
            mediaType = mediaType
        )
        return result.map { saved ->
            val entity = SavedMediaEntity(
                savedUri = saved.savedUri.toString(),
                originKey = uri.toString(),
                fileName = saved.fileName,
                mimeType = mime,
                mediaType = mediaType.name,
                source = MediaSource.IMPORTED.name,
                sizeBytes = saved.sizeBytes
            )
            val id = dao.insertSavedMedia(entity)
            entity.copy(id = id)
        }
    }

    suspend fun analyzeSocialUrl(rawUrl: String): SocialMediaExtractor.ExtractResult {
        return extractor.analyzeUrl(rawUrl)
    }

    fun extractFirstUrl(text: String): String? = extractor.extractFirstUrl(text)

    suspend fun downloadSocialMedia(
        media: AnalyzedMedia,
        onProgress: (downloadedBytes: Long, totalBytes: Long) -> Unit
    ): Result<SavedMediaEntity> {
        val result = extractor.downloadToGallery(media, onProgress)
        dao.insertLinkHistory(
            LinkHistoryEntity(
                url = media.originalUrl,
                title = media.title,
                platform = media.platform.displayName,
                mediaType = media.mediaType.name,
                succeeded = result.isSuccess
            )
        )
        return result.map { saved ->
            val entity = SavedMediaEntity(
                savedUri = saved.savedUri.toString(),
                originKey = media.mediaUrl,
                fileName = saved.fileName,
                mimeType = media.mimeType,
                mediaType = media.mediaType.name,
                source = MediaSource.SOCIAL_DOWNLOAD.name,
                sizeBytes = saved.sizeBytes
            )
            val id = dao.insertSavedMedia(entity)
            entity.copy(id = id)
        }
    }

    suspend fun deleteSavedItems(items: List<SavedMediaEntity>, deleteFilesFromGallery: Boolean) {
        if (deleteFilesFromGallery) {
            items.forEach { mediaStoreHelper.deleteSavedFile(it.savedUri) }
        }
        dao.deleteSavedMediaByIds(items.map { it.id })
    }

    suspend fun setSavedFavorite(id: Long, favorite: Boolean) {
        dao.setFavorite(id, favorite)
    }

    suspend fun cleanupMissingSavedEntries(): Int {
        val all = dao.getAllSavedMediaOnce()
        val missingIds = all.filterNot { mediaStoreHelper.isMediaAccessible(it.savedUri) }.map { it.id }
        if (missingIds.isNotEmpty()) {
            dao.deleteSavedMediaByIds(missingIds)
        }
        return missingIds.size
    }

    suspend fun getCacheSizeBytes(): Long = mediaStoreHelper.getCacheSizeBytes()

    suspend fun clearAppCache(): Long = mediaStoreHelper.clearCacheDir()

    suspend fun deleteLinkHistory(id: Long) = dao.deleteLinkHistoryById(id)

    suspend fun clearLinkHistory() = dao.clearLinkHistory()

    suspend fun inspectToolMedia(uri: Uri): Result<SelectedToolMedia> {
        return mediaProcessor.inspectMedia(uri)
    }

    suspend fun readMediaDetail(payload: ViewerPayload): MediaDetailInfo {
        return mediaProcessor.readMediaDetail(payload)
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
    ): Long {
        return mediaProcessor.estimatePhotoSizeBytes(
            uri = uri,
            quality = quality,
            resolutionPreset = resolutionPreset,
            format = format,
            targetSizeBytes = targetSizeBytes,
            cropRatio = cropRatio,
            extraRotateDegrees = extraRotateDegrees,
            flipHorizontal = flipHorizontal
        )
    }

    suspend fun processToolPhoto(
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
    ): Result<ToolProcessedResult> {
        val result = mediaProcessor.processPhoto(
            source = source,
            mode = mode,
            quality = quality,
            resolutionPreset = resolutionPreset,
            targetFormat = targetFormat,
            targetSizeBytes = targetSizeBytes,
            cropRatio = cropRatio,
            extraRotateDegrees = extraRotateDegrees,
            flipHorizontal = flipHorizontal,
            stripExif = stripExif
        )
        return result.map { saved ->
            val mediaSource = if (mode == ToolMode.COMPRESS) {
                MediaSource.COMPRESSED
            } else {
                MediaSource.CONVERTED
            }
            val entity = SavedMediaEntity(
                savedUri = saved.savedUri.toString(),
                originKey = "tool_${mode.name}_${System.currentTimeMillis()}_${source.fileName}",
                fileName = saved.fileName,
                mimeType = targetFormat.mimeType,
                mediaType = MediaType.PHOTO.name,
                source = mediaSource.name,
                sizeBytes = saved.sizeBytes
            )
            val id = dao.insertSavedMedia(entity)
            ToolProcessedResult(
                savedRecordId = id,
                savedUri = saved.savedUri,
                fileName = saved.fileName,
                mimeType = targetFormat.mimeType,
                mediaType = MediaType.PHOTO,
                originalSizeBytes = source.sizeBytes,
                outputSizeBytes = saved.sizeBytes,
                outputFormatLabel = targetFormat.label,
                mode = mode,
                originalUri = source.uri
            )
        }
    }

    suspend fun processBatchPhotos(
        uris: List<Uri>,
        mode: ToolMode,
        quality: Int,
        resolutionPreset: PhotoResolutionPreset,
        targetFormat: PhotoFormat,
        targetSizeBytes: Long? = null,
        stripExif: Boolean = true,
        onProgress: (done: Int, total: Int, currentName: String) -> Unit
    ): BatchToolResult {
        val total = uris.size
        val savedItems = mutableListOf<ToolProcessedResult>()
        var totalOrig = 0L
        var totalOut = 0L

        uris.forEachIndexed { index, uri ->
            val media = mediaProcessor.inspectMedia(uri).getOrNull()
            if (media == null) {
                onProgress(index + 1, total, "Melewati item ${index + 1}")
                return@forEachIndexed
            }
            onProgress(index, total, media.fileName)
            val res = processToolPhoto(
                source = media,
                mode = if (mode == ToolMode.CONVERT) ToolMode.CONVERT else ToolMode.COMPRESS,
                quality = quality,
                resolutionPreset = resolutionPreset,
                targetFormat = targetFormat,
                targetSizeBytes = targetSizeBytes,
                stripExif = stripExif
            )
            res.onSuccess { item ->
                savedItems.add(item)
                totalOrig += item.originalSizeBytes
                totalOut += item.outputSizeBytes
            }
            onProgress(index + 1, total, media.fileName)
        }

        return BatchToolResult(
            successCount = savedItems.size,
            totalCount = total,
            totalOriginalBytes = totalOrig,
            totalOutputBytes = totalOut,
            savedItems = savedItems
        )
    }

    suspend fun processToolVideo(
        source: SelectedToolMedia,
        mode: ToolMode,
        qualityPreset: VideoQualityPreset,
        targetFormat: VideoFormat,
        targetSizeBytes: Long? = null,
        onProgress: (Float) -> Unit
    ): Result<ToolProcessedResult> {
        val result = mediaProcessor.processVideo(
            source = source,
            mode = mode,
            qualityPreset = qualityPreset,
            targetFormat = targetFormat,
            targetSizeBytes = targetSizeBytes,
            onProgress = onProgress
        )
        return result.map { saved ->
            val mediaSource = if (mode == ToolMode.COMPRESS) {
                MediaSource.COMPRESSED
            } else {
                MediaSource.CONVERTED
            }
            val formatLabel = when {
                mode == ToolMode.COMPRESS && targetSizeBytes != null -> "Target MP4"
                mode == ToolMode.COMPRESS -> "${qualityPreset.label} (MP4)"
                else -> targetFormat.label
            }
            val entity = SavedMediaEntity(
                savedUri = saved.savedUri.toString(),
                originKey = "tool_${mode.name}_${System.currentTimeMillis()}_${source.fileName}",
                fileName = saved.fileName,
                mimeType = targetFormat.mimeType,
                mediaType = MediaType.VIDEO.name,
                source = mediaSource.name,
                sizeBytes = saved.sizeBytes
            )
            val id = dao.insertSavedMedia(entity)
            ToolProcessedResult(
                savedRecordId = id,
                savedUri = saved.savedUri,
                fileName = saved.fileName,
                mimeType = targetFormat.mimeType,
                mediaType = MediaType.VIDEO,
                originalSizeBytes = source.sizeBytes,
                outputSizeBytes = saved.sizeBytes,
                outputFormatLabel = formatLabel,
                mode = mode
            )
        }
    }

    suspend fun splitToolVideo(
        source: SelectedToolMedia,
        segmentDurationMs: Long = 30_000L,
        onProgress: (progress: Float, currentPart: Int, totalParts: Int) -> Unit
    ): Result<SplitVideoResult> {
        val result = mediaProcessor.splitVideo(
            source = source,
            segmentDurationMs = segmentDurationMs,
            onProgress = onProgress
        )
        return result.map { savedList ->
            val items = savedList.mapIndexed { idx, saved ->
                val entity = SavedMediaEntity(
                    savedUri = saved.savedUri.toString(),
                    originKey = "tool_SPLIT_${System.currentTimeMillis()}_${idx + 1}_${source.fileName}",
                    fileName = saved.fileName,
                    mimeType = "video/mp4",
                    mediaType = MediaType.VIDEO.name,
                    source = MediaSource.CONVERTED.name,
                    sizeBytes = saved.sizeBytes
                )
                val id = dao.insertSavedMedia(entity)
                ToolProcessedResult(
                    savedRecordId = id,
                    savedUri = saved.savedUri,
                    fileName = saved.fileName,
                    mimeType = "video/mp4",
                    mediaType = MediaType.VIDEO,
                    originalSizeBytes = source.sizeBytes,
                    outputSizeBytes = saved.sizeBytes,
                    outputFormatLabel = "Bagian ${idx + 1}",
                    mode = ToolMode.EDIT_SPLIT
                )
            }
            SplitVideoResult(
                segmentCount = items.size,
                totalOutputBytes = items.sumOf { it.outputSizeBytes },
                segments = items
            )
        }
    }

    suspend fun createQuoteCard(
        quoteText: String,
        author: String,
        theme: QuoteTheme,
        align: QuoteAlign,
        fontSize: QuoteFontSize
    ): Result<ToolProcessedResult> {
        val result = mediaProcessor.renderQuote(quoteText, author, theme, align, fontSize)
        return result.map { saved ->
            val entity = SavedMediaEntity(
                savedUri = saved.savedUri.toString(),
                originKey = "studio_quote_${System.currentTimeMillis()}",
                fileName = saved.fileName,
                mimeType = "image/png",
                mediaType = MediaType.PHOTO.name,
                source = MediaSource.QUOTE_CREATED.name,
                sizeBytes = saved.sizeBytes
            )
            val id = dao.insertSavedMedia(entity)
            ToolProcessedResult(
                savedRecordId = id,
                savedUri = saved.savedUri,
                fileName = saved.fileName,
                mimeType = "image/png",
                mediaType = MediaType.PHOTO,
                originalSizeBytes = saved.sizeBytes,
                outputSizeBytes = saved.sizeBytes,
                outputFormatLabel = "Quote 9:16",
                mode = ToolMode.EDIT_SPLIT
            )
        }
    }

    suspend fun applyBatchWatermark(
        uris: List<Uri>,
        config: WatermarkConfig,
        onProgress: (done: Int, total: Int) -> Unit
    ): BatchToolResult {
        val total = uris.size
        val savedItems = mutableListOf<ToolProcessedResult>()
        var totalOut = 0L
        uris.forEachIndexed { idx, uri ->
            val res = mediaProcessor.applyWatermark(uri, config)
            res.onSuccess { saved ->
                val entity = SavedMediaEntity(
                    savedUri = saved.savedUri.toString(),
                    originKey = "studio_wm_${System.currentTimeMillis()}_$idx",
                    fileName = saved.fileName,
                    mimeType = "image/jpeg",
                    mediaType = MediaType.PHOTO.name,
                    source = MediaSource.WATERMARKED.name,
                    sizeBytes = saved.sizeBytes
                )
                val id = dao.insertSavedMedia(entity)
                totalOut += saved.sizeBytes
                savedItems.add(
                    ToolProcessedResult(
                        savedRecordId = id,
                        savedUri = saved.savedUri,
                        fileName = saved.fileName,
                        mimeType = "image/jpeg",
                        mediaType = MediaType.PHOTO,
                        originalSizeBytes = saved.sizeBytes,
                        outputSizeBytes = saved.sizeBytes,
                        outputFormatLabel = "Watermark",
                        mode = ToolMode.EDIT_SPLIT
                    )
                )
            }
            onProgress(idx + 1, total)
        }
        return BatchToolResult(
            successCount = savedItems.size,
            totalCount = total,
            totalOriginalBytes = totalOut,
            totalOutputBytes = totalOut,
            savedItems = savedItems
        )
    }

    suspend fun extractAudioFromVideo(
        source: SelectedToolMedia,
        onProgress: (Float) -> Unit
    ): Result<AudioExtractResult> {
        val res = mediaProcessor.extractAudio(source, onProgress)
        return res.map { saved ->
            val entity = SavedMediaEntity(
                savedUri = saved.savedUri.toString(),
                originKey = "studio_audio_${System.currentTimeMillis()}_${source.fileName}",
                fileName = saved.fileName,
                mimeType = "audio/mp4",
                mediaType = MediaType.AUDIO.name,
                source = MediaSource.AUDIO_EXTRACTED.name,
                sizeBytes = saved.sizeBytes
            )
            val id = dao.insertSavedMedia(entity)
            AudioExtractResult(
                savedRecordId = id,
                savedUri = saved.savedUri,
                fileName = saved.fileName,
                mimeType = "audio/mp4",
                sizeBytes = saved.sizeBytes,
                durationMs = source.durationMs
            )
        }
    }

    suspend fun createQrCodeCard(
        rawLink: String,
        label: String,
        theme: QrTheme,
        includeCardFrame: Boolean
    ): Result<ToolProcessedResult> {
        val result = mediaProcessor.renderQrCode(
            rawLink = rawLink,
            label = label,
            theme = theme,
            includeCardFrame = includeCardFrame
        )
        return result.map { saved ->
            val entity = SavedMediaEntity(
                savedUri = saved.savedUri.toString(),
                originKey = "studio_qr_${System.currentTimeMillis()}",
                fileName = saved.fileName,
                mimeType = "image/png",
                mediaType = MediaType.PHOTO.name,
                source = MediaSource.QR_CREATED.name,
                sizeBytes = saved.sizeBytes
            )
            val id = dao.insertSavedMedia(entity)
            ToolProcessedResult(
                savedRecordId = id,
                savedUri = saved.savedUri,
                fileName = saved.fileName,
                mimeType = "image/png",
                mediaType = MediaType.PHOTO,
                originalSizeBytes = saved.sizeBytes,
                outputSizeBytes = saved.sizeBytes,
                outputFormatLabel = "QR Code",
                mode = ToolMode.EDIT_SPLIT
            )
        }
    }

    suspend fun renderStickerPreview(sourceUri: Uri, config: StickerConfig): Result<Bitmap> {
        return mediaProcessor.renderStickerPreview(sourceUri, config)
    }

    suspend fun createSticker(sourceUri: Uri, config: StickerConfig): Result<ToolProcessedResult> {
        val result = mediaProcessor.createSticker(sourceUri, config)
        return result.map { saved ->
            val entity = SavedMediaEntity(
                savedUri = saved.savedUri.toString(),
                originKey = "studio_sticker_${System.currentTimeMillis()}",
                fileName = saved.fileName,
                mimeType = "image/webp",
                mediaType = MediaType.PHOTO.name,
                source = MediaSource.STICKER_CREATED.name,
                sizeBytes = saved.sizeBytes
            )
            val id = dao.insertSavedMedia(entity)
            ToolProcessedResult(
                savedRecordId = id,
                savedUri = saved.savedUri,
                fileName = saved.fileName,
                mimeType = "image/webp",
                mediaType = MediaType.PHOTO,
                originalSizeBytes = saved.sizeBytes,
                outputSizeBytes = saved.sizeBytes,
                outputFormatLabel = "Stiker 512×512",
                mode = ToolMode.EDIT_SPLIT
            )
        }
    }

    suspend fun removeBackgroundBitmap(
        sourceUri: Uri,
        engine: BgRemoveEngine,
        tolerance: Int
    ): Result<Bitmap> {
        return mediaProcessor.removeBackgroundBitmap(sourceUri, engine, tolerance)
    }

    suspend fun saveBackgroundCutout(
        cutout: Bitmap,
        fillPreset: BgFillPreset
    ): Result<ToolProcessedResult> {
        val result = mediaProcessor.saveBackgroundCutout(cutout, fillPreset)
        return result.map { saved ->
            val entity = SavedMediaEntity(
                savedUri = saved.savedUri.toString(),
                originKey = "studio_bg_${System.currentTimeMillis()}",
                fileName = saved.fileName,
                mimeType = "image/png",
                mediaType = MediaType.PHOTO.name,
                source = MediaSource.BG_REMOVED.name,
                sizeBytes = saved.sizeBytes
            )
            val id = dao.insertSavedMedia(entity)
            ToolProcessedResult(
                savedRecordId = id,
                savedUri = saved.savedUri,
                fileName = saved.fileName,
                mimeType = "image/png",
                mediaType = MediaType.PHOTO,
                originalSizeBytes = saved.sizeBytes,
                outputSizeBytes = saved.sizeBytes,
                outputFormatLabel = "Hapus BG",
                mode = ToolMode.EDIT_SPLIT
            )
        }
    }

    suspend fun renderScanPreview(sourceUri: Uri, filter: ScanFilter, rotationDeg: Int): Bitmap? {
        return mediaProcessor.renderScanPreview(sourceUri, filter, rotationDeg)
    }

    suspend fun saveScannedPhotos(
        sourceUris: List<Uri>,
        filter: ScanFilter,
        rotationDeg: Int,
        exportPdf: Boolean,
        onProgress: (done: Int, total: Int) -> Unit
    ): Result<ScanSaveResult> {
        val result = mediaProcessor.processScanPages(sourceUris, filter, rotationDeg, exportPdf, onProgress)
        return result.map { (pages, pdf) ->
            val savedItems = pages.mapIndexed { idx, saved ->
                val entity = SavedMediaEntity(
                    savedUri = saved.savedUri.toString(),
                    originKey = "studio_scan_${System.currentTimeMillis()}_${idx + 1}",
                    fileName = saved.fileName,
                    mimeType = "image/jpeg",
                    mediaType = MediaType.PHOTO.name,
                    source = MediaSource.SCAN_CREATED.name,
                    sizeBytes = saved.sizeBytes
                )
                val id = dao.insertSavedMedia(entity)
                ToolProcessedResult(
                    savedRecordId = id,
                    savedUri = saved.savedUri,
                    fileName = saved.fileName,
                    mimeType = "image/jpeg",
                    mediaType = MediaType.PHOTO,
                    originalSizeBytes = saved.sizeBytes,
                    outputSizeBytes = saved.sizeBytes,
                    outputFormatLabel = "Scan Hal ${idx + 1}",
                    mode = ToolMode.EDIT_SPLIT
                )
            }
            val pdfResult = pdf?.let {
                ScanPdfResult(
                    savedUri = it.savedUri,
                    fileName = it.fileName,
                    pageCount = savedItems.size,
                    sizeBytes = it.sizeBytes
                )
            }
            ScanSaveResult(pages = savedItems, pdfResult = pdfResult)
        }
    }

    suspend fun persistMlKitScan(
        pageUris: List<Uri>,
        pdfUri: Uri?
    ): Result<ScanSaveResult> {
        val result = mediaProcessor.persistMlKitScan(pageUris, pdfUri)
        return result.map { (pages, pdf) ->
            val savedItems = pages.mapIndexed { idx, saved ->
                val entity = SavedMediaEntity(
                    savedUri = saved.savedUri.toString(),
                    originKey = "studio_mlscan_${System.currentTimeMillis()}_${idx + 1}",
                    fileName = saved.fileName,
                    mimeType = "image/jpeg",
                    mediaType = MediaType.PHOTO.name,
                    source = MediaSource.SCAN_CREATED.name,
                    sizeBytes = saved.sizeBytes
                )
                val id = dao.insertSavedMedia(entity)
                ToolProcessedResult(
                    savedRecordId = id,
                    savedUri = saved.savedUri,
                    fileName = saved.fileName,
                    mimeType = "image/jpeg",
                    mediaType = MediaType.PHOTO,
                    originalSizeBytes = saved.sizeBytes,
                    outputSizeBytes = saved.sizeBytes,
                    outputFormatLabel = "Scan Hal ${idx + 1}",
                    mode = ToolMode.EDIT_SPLIT
                )
            }
            val pdfResult = pdf?.let {
                ScanPdfResult(
                    savedUri = it.savedUri,
                    fileName = it.fileName,
                    pageCount = savedItems.size.coerceAtLeast(pageUris.size),
                    sizeBytes = it.sizeBytes
                )
            }
            ScanSaveResult(pages = savedItems, pdfResult = pdfResult)
        }
    }
}
