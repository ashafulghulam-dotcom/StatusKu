package com.example.data.repository

import android.net.Uri
import com.example.data.db.LinkHistoryEntity
import com.example.data.db.SavedMediaEntity
import com.example.data.db.StatusKuDao
import com.example.data.media.MediaStoreHelper
import com.example.data.model.AnalyzedMedia
import com.example.data.model.MediaSource
import com.example.data.model.StatusItem
import com.example.data.model.ThemeMode
import com.example.data.model.WhatsAppVariant
import com.example.data.network.SocialMediaExtractor
import com.example.data.prefs.AppPreferences
import com.example.data.prefs.AppSettings
import kotlinx.coroutines.flow.Flow

class StatusKuRepository(
    private val dao: StatusKuDao,
    private val prefs: AppPreferences,
    val mediaStoreHelper: MediaStoreHelper,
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

    suspend fun deleteLinkHistory(id: Long) = dao.deleteLinkHistoryById(id)

    suspend fun clearLinkHistory() = dao.clearLinkHistory()
}
