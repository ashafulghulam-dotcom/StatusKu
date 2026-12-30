package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.LinkHistoryEntity
import com.example.data.db.SavedMediaEntity
import com.example.data.media.MediaStoreHelper
import com.example.data.model.AnalyzedMedia
import com.example.data.model.DownloadTaskState
import com.example.data.model.MainTab
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import com.example.data.model.SavedFilter
import com.example.data.model.SocialUiResult
import com.example.data.model.StatusFilter
import com.example.data.model.StatusItem
import com.example.data.model.ThemeMode
import com.example.data.model.ViewerPayload
import com.example.data.model.WhatsAppVariant
import com.example.data.network.SocialMediaExtractor
import com.example.data.prefs.AppSettings
import com.example.data.repository.StatusKuRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class StatusUiState(
    val activeVariant: WhatsAppVariant = WhatsAppVariant.STANDARD,
    val hasPermission: Boolean = false,
    val isLoading: Boolean = false,
    val items: List<StatusItem> = emptyList(),
    val filter: StatusFilter = StatusFilter.ALL,
    val selectedKeys: Set<String> = emptySet(),
    val isSavingBatch: Boolean = false
) {
    val isSelectionMode: Boolean get() = selectedKeys.isNotEmpty()
    val filteredItems: List<StatusItem>
        get() = when (filter) {
            StatusFilter.ALL -> items
            StatusFilter.PHOTO -> items.filter { it.mediaType == MediaType.PHOTO }
            StatusFilter.VIDEO -> items.filter { it.mediaType == MediaType.VIDEO }
        }
}

data class SavedUiState(
    val allItems: List<SavedMediaEntity> = emptyList(),
    val filter: SavedFilter = SavedFilter.ALL,
    val selectedIds: Set<Long> = emptySet()
) {
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    val filteredItems: List<SavedMediaEntity>
        get() = when (filter) {
            SavedFilter.ALL -> allItems
            SavedFilter.WA_STATUS -> allItems.filter {
                it.source == MediaSource.WHATSAPP_STATUS.name ||
                    it.source == MediaSource.WHATSAPP_BUSINESS_STATUS.name
            }
            SavedFilter.SOCIAL -> allItems.filter {
                it.source == MediaSource.SOCIAL_DOWNLOAD.name ||
                    it.source == MediaSource.IMPORTED.name
            }
            SavedFilter.PHOTO -> allItems.filter { it.mediaType == MediaType.PHOTO.name }
            SavedFilter.VIDEO -> allItems.filter { it.mediaType == MediaType.VIDEO.name }
        }
    val totalSizeBytes: Long get() = allItems.sumOf { it.sizeBytes.coerceAtLeast(0L) }
}

class MainViewModel(
    private val repository: StatusKuRepository
) : ViewModel() {

    val mediaStoreHelper: MediaStoreHelper get() = repository.mediaStoreHelper

    val settings: StateFlow<AppSettings> = repository.settings
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = AppSettings()
        )

    private val _currentTab = MutableStateFlow(MainTab.STATUS)
    val currentTab: StateFlow<MainTab> = _currentTab.asStateFlow()

    private val _statusState = MutableStateFlow(StatusUiState())
    val statusState: StateFlow<StatusUiState> = _statusState.asStateFlow()

    private val _savedFilter = MutableStateFlow(SavedFilter.ALL)
    private val _selectedSavedIds = MutableStateFlow<Set<Long>>(emptySet())

    val savedState: StateFlow<SavedUiState> = combine(
        repository.savedMedia,
        _savedFilter,
        _selectedSavedIds
    ) { items, filter, selectedIds ->
        val validIds = items.map { it.id }.toSet()
        SavedUiState(
            allItems = items,
            filter = filter,
            selectedIds = selectedIds.intersect(validIds)
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = SavedUiState()
    )

    val linkHistory: StateFlow<List<LinkHistoryEntity>> = repository.linkHistory
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _urlInput = MutableStateFlow("")
    val urlInput: StateFlow<String> = _urlInput.asStateFlow()

    private val _socialResult = MutableStateFlow<SocialUiResult>(SocialUiResult.Idle)
    val socialResult: StateFlow<SocialUiResult> = _socialResult.asStateFlow()

    private val _downloadTask = MutableStateFlow(DownloadTaskState())
    val downloadTask: StateFlow<DownloadTaskState> = _downloadTask.asStateFlow()

    private val _viewerPayload = MutableStateFlow<ViewerPayload?>(null)
    val viewerPayload: StateFlow<ViewerPayload?> = _viewerPayload.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var savedKeysCache: Set<String> = emptySet()
    private var downloadJob: Job? = null

    init {
        viewModelScope.launch {
            repository.savedOriginKeys.collect { keys ->
                savedKeysCache = keys.toSet()
                _statusState.update { current ->
                    current.copy(
                        items = current.items.map { item ->
                            item.copy(
                                isSaved = savedKeysCache.contains(item.uri.toString()) ||
                                    savedKeysCache.contains(
                                        MediaStoreHelper.buildFileKey(item.variant, item.fileName)
                                    )
                            )
                        }
                    )
                }
            }
        }
        viewModelScope.launch {
            repository.settings.collect { appSettings ->
                val active = appSettings.activeVariant
                val uriStr = treeUriFor(appSettings, active)
                val hasPerm = mediaStoreHelper.hasPersistedReadPermission(uriStr)
                val variantChanged = _statusState.value.activeVariant != active
                val permChanged = _statusState.value.hasPermission != hasPerm
                _statusState.update {
                    it.copy(
                        activeVariant = active,
                        hasPermission = hasPerm,
                        selectedKeys = if (variantChanged) emptySet() else it.selectedKeys
                    )
                }
                if (hasPerm && uriStr != null && (variantChanged || permChanged || _statusState.value.items.isEmpty())) {
                    loadStatusesInternal(uriStr, active)
                } else if (!hasPerm) {
                    _statusState.update { it.copy(items = emptyList(), isLoading = false) }
                }
            }
        }
    }

    fun selectTab(tab: MainTab) {
        _currentTab.value = tab
    }

    fun setShowSettings(visible: Boolean) {
        _showSettings.value = visible
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            repository.setThemeMode(mode)
        }
    }

    fun selectWhatsAppVariant(variant: WhatsAppVariant) {
        viewModelScope.launch {
            repository.setActiveVariant(variant)
        }
    }

    fun onFolderGranted(variant: WhatsAppVariant, uri: Uri) {
        viewModelScope.launch {
            runCatching {
                repository.persistAndSaveFolder(variant, uri)
                repository.setActiveVariant(variant)
                emitMessage("Folder ${variant.label} terhubung.")
            }.onFailure {
                emitMessage("Gagal menyimpan izin folder. Pastikan memilih folder .Statuses.")
            }
        }
    }

    fun disconnectFolder(variant: WhatsAppVariant) {
        viewModelScope.launch {
            val currentUri = treeUriFor(settings.value, variant)
            repository.disconnectFolder(variant, currentUri)
            emitMessage("Akses folder ${variant.label} diputus.")
        }
    }

    fun refreshStatuses() {
        val appSettings = settings.value
        val variant = appSettings.activeVariant
        val uriStr = treeUriFor(appSettings, variant)
        if (uriStr == null || !mediaStoreHelper.hasPersistedReadPermission(uriStr)) {
            _statusState.update { it.copy(hasPermission = false, items = emptyList()) }
            return
        }
        loadStatusesInternal(uriStr, variant)
    }

    private fun loadStatusesInternal(uriStr: String, variant: WhatsAppVariant) {
        viewModelScope.launch {
            _statusState.update { it.copy(isLoading = true) }
            val loaded = repository.loadStatuses(uriStr, variant, savedKeysCache)
            _statusState.update {
                it.copy(
                    items = loaded,
                    isLoading = false,
                    hasPermission = true,
                    selectedKeys = it.selectedKeys.intersect(loaded.map { item -> item.uri.toString() }.toSet())
                )
            }
        }
    }

    fun setStatusFilter(filter: StatusFilter) {
        _statusState.update { it.copy(filter = filter) }
    }

    fun toggleStatusSelection(item: StatusItem) {
        val key = item.uri.toString()
        _statusState.update { current ->
            val next = if (key in current.selectedKeys) {
                current.selectedKeys - key
            } else {
                current.selectedKeys + key
            }
            current.copy(selectedKeys = next)
        }
    }

    fun selectAllStatuses() {
        _statusState.update { current ->
            val visibleKeys = current.filteredItems.map { it.uri.toString() }.toSet()
            val allSelected = visibleKeys.isNotEmpty() && visibleKeys.all { it in current.selectedKeys }
            current.copy(selectedKeys = if (allSelected) emptySet() else visibleKeys)
        }
    }

    fun clearStatusSelection() {
        _statusState.update { it.copy(selectedKeys = emptySet()) }
    }

    fun saveStatusItem(item: StatusItem) {
        viewModelScope.launch {
            repository.saveStatusItem(item)
                .onSuccess {
                    emitMessage("Berhasil disimpan ke Galeri (StatusKu)")
                    updateViewerSavedState(item.uri, Uri.parse(it.savedUri), it.id)
                }
                .onFailure { err ->
                    emitMessage(err.localizedMessage ?: "Gagal menyimpan status.")
                }
        }
    }

    fun saveSelectedStatuses() {
        val targets = _statusState.value.items.filter { it.uri.toString() in _statusState.value.selectedKeys }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            _statusState.update { it.copy(isSavingBatch = true) }
            var successCount = 0
            targets.forEach { item ->
                if (repository.saveStatusItem(item).isSuccess) {
                    successCount++
                }
            }
            _statusState.update { it.copy(isSavingBatch = false, selectedKeys = emptySet()) }
            emitMessage("$successCount dari ${targets.size} status berhasil disimpan ke Galeri.")
        }
    }

    fun importMediaUri(uri: Uri, switchToSaved: Boolean = false) {
        viewModelScope.launch {
            repository.importSharedMedia(uri)
                .onSuccess {
                    emitMessage("Media berhasil disimpan ke Galeri (StatusKu)")
                    if (switchToSaved) {
                        _currentTab.value = MainTab.SAVED
                    }
                }
                .onFailure {
                    emitMessage("Gagal mengimpor media yang dipilih.")
                }
        }
    }

    fun onUrlInputChanged(value: String) {
        _urlInput.value = value
        if (value.isBlank() && _socialResult.value !is SocialUiResult.Idle) {
            _socialResult.value = SocialUiResult.Idle
        }
    }

    fun handleIncomingSharedText(text: String) {
        val found = repository.extractFirstUrl(text) ?: text.trim()
        _urlInput.value = found
        _currentTab.value = MainTab.SOCIAL
        if (found.startsWith("http", ignoreCase = true)) {
            analyzeSocialUrl(found)
        }
    }

    fun analyzeSocialUrl(overrideUrl: String? = null) {
        val target = (overrideUrl ?: _urlInput.value).trim()
        if (target.isBlank()) {
            emitMessage("Tempel tautan terlebih dahulu.")
            return
        }
        _urlInput.value = target
        viewModelScope.launch {
            _socialResult.value = SocialUiResult.Analyzing
            when (val res = repository.analyzeSocialUrl(target)) {
                is SocialMediaExtractor.ExtractResult.Success -> {
                    _socialResult.value = SocialUiResult.Preview(
                        media = res.media,
                        alternatives = res.alternatives
                    )
                }
                is SocialMediaExtractor.ExtractResult.Failure -> {
                    _socialResult.value = SocialUiResult.Error(
                        message = res.title,
                        detail = res.detail,
                        openableUrl = res.openableUrl
                    )
                }
            }
        }
    }

    fun downloadAllMedia(items: List<AnalyzedMedia>) {
        if (items.isEmpty()) return
        if (items.size == 1) {
            downloadAnalyzedMedia(items.first())
            return
        }
        if (_downloadTask.value.isActive) {
            emitMessage("Tunggu unduhan aktif selesai.")
            return
        }
        downloadJob = viewModelScope.launch {
            var successCount = 0
            items.forEachIndexed { index, media ->
                _downloadTask.value = DownloadTaskState(
                    url = media.originalUrl,
                    title = "${index + 1}/${items.size}: ${media.title}",
                    isActive = true,
                    downloadedBytes = 0L,
                    totalBytes = media.estimatedSizeBytes,
                    progress = (index.toFloat() / items.size.toFloat()),
                    statusText = "Mengunduh ${index + 1} dari ${items.size}…"
                )
                val res = repository.downloadSocialMedia(media) { downloaded, total ->
                    val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
                    _downloadTask.update {
                        it.copy(
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            progress = frac,
                            statusText = "${index + 1}/${items.size} • ${MediaStoreHelper.formatFileSize(downloaded)}"
                        )
                    }
                }
                if (res.isSuccess) successCount++
            }
            _downloadTask.value = DownloadTaskState()
            emitMessage("$successCount dari ${items.size} media berhasil disimpan ke Galeri!")
            if (successCount > 0) {
                _socialResult.value = SocialUiResult.Idle
                _urlInput.value = ""
            }
        }
    }

    fun downloadAnalyzedMedia(media: AnalyzedMedia) {
        if (_downloadTask.value.isActive) {
            emitMessage("Tunggu unduhan aktif selesai.")
            return
        }
        downloadJob = viewModelScope.launch {
            _downloadTask.value = DownloadTaskState(
                url = media.originalUrl,
                title = media.title,
                isActive = true,
                downloadedBytes = 0L,
                totalBytes = media.estimatedSizeBytes,
                progress = 0f,
                statusText = "Menghubungkan…"
            )
            try {
                val result = repository.downloadSocialMedia(media) { downloaded, total ->
                    val frac = if (total > 0L) (downloaded.toFloat() / total.toFloat()).coerceIn(0f, 1f) else -1f
                    val text = if (total > 0L) {
                        "${MediaStoreHelper.formatFileSize(downloaded)} / ${MediaStoreHelper.formatFileSize(total)}"
                    } else {
                        MediaStoreHelper.formatFileSize(downloaded)
                    }
                    _downloadTask.update {
                        it.copy(
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            progress = frac,
                            statusText = text
                        )
                    }
                }
                _downloadTask.value = DownloadTaskState()
                result
                    .onSuccess {
                        emitMessage("Unduhan selesai dan disimpan ke Galeri!")
                        _socialResult.value = SocialUiResult.Idle
                        _urlInput.value = ""
                    }
                    .onFailure { err ->
                        emitMessage("Unduhan gagal: ${err.localizedMessage ?: "Kesalahan jaringan"}")
                    }
            } catch (_: CancellationException) {
                _downloadTask.value = DownloadTaskState()
                emitMessage("Unduhan dibatalkan.")
            }
        }
    }

    fun cancelActiveDownload() {
        downloadJob?.cancel()
        downloadJob = null
        _downloadTask.value = DownloadTaskState()
    }

    fun useHistoryUrl(url: String) {
        _urlInput.value = url
        analyzeSocialUrl(url)
    }

    fun deleteHistoryItem(id: Long) {
        viewModelScope.launch {
            repository.deleteLinkHistory(id)
        }
    }

    fun clearAllHistory() {
        viewModelScope.launch {
            repository.clearLinkHistory()
            emitMessage("Riwayat tautan dibersihkan.")
        }
    }

    fun setSavedFilter(filter: SavedFilter) {
        _savedFilter.value = filter
    }

    fun toggleSavedSelection(id: Long) {
        _selectedSavedIds.update { current ->
            if (id in current) current - id else current + id
        }
    }

    fun selectAllSaved() {
        val visible = savedState.value.filteredItems.map { it.id }.toSet()
        _selectedSavedIds.update { current ->
            if (visible.isNotEmpty() && visible.all { it in current }) emptySet() else visible
        }
    }

    fun clearSavedSelection() {
        _selectedSavedIds.value = emptySet()
    }

    fun deleteSelectedSaved(deleteFromGallery: Boolean) {
        val ids = _selectedSavedIds.value
        val targets = savedState.value.allItems.filter { it.id in ids }
        if (targets.isEmpty()) return
        viewModelScope.launch {
            repository.deleteSavedItems(targets, deleteFromGallery)
            _selectedSavedIds.value = emptySet()
            emitMessage("${targets.size} item dihapus.")
        }
    }

    fun deleteSingleSaved(entity: SavedMediaEntity, deleteFromGallery: Boolean) {
        viewModelScope.launch {
            repository.deleteSavedItems(listOf(entity), deleteFromGallery)
            if (_viewerPayload.value?.savedRecordId == entity.id) {
                _viewerPayload.value = null
            }
            emitMessage("Media dihapus.")
        }
    }

    fun openStatusViewer(item: StatusItem) {
        _viewerPayload.value = ViewerPayload(
            uri = item.uri,
            fileName = item.fileName,
            mimeType = item.mimeType,
            mediaType = item.mediaType,
            sizeBytes = item.sizeBytes,
            sourceLabel = item.variant.label,
            timestamp = item.lastModified,
            isAlreadySaved = item.isSaved,
            variant = item.variant
        )
    }

    fun openSavedViewer(entity: SavedMediaEntity) {
        val type = runCatching { MediaType.valueOf(entity.mediaType) }.getOrDefault(MediaType.PHOTO)
        val sourceLabel = when (entity.source) {
            MediaSource.WHATSAPP_STATUS.name -> "Status WA"
            MediaSource.WHATSAPP_BUSINESS_STATUS.name -> "WA Business"
            MediaSource.SOCIAL_DOWNLOAD.name -> "Sosmed"
            else -> "Diimpor"
        }
        val variant = if (entity.source == MediaSource.WHATSAPP_BUSINESS_STATUS.name) {
            WhatsAppVariant.BUSINESS
        } else {
            WhatsAppVariant.STANDARD
        }
        _viewerPayload.value = ViewerPayload(
            uri = Uri.parse(entity.savedUri),
            fileName = entity.fileName,
            mimeType = entity.mimeType,
            mediaType = type,
            sizeBytes = entity.sizeBytes,
            sourceLabel = sourceLabel,
            timestamp = entity.savedAt,
            isAlreadySaved = true,
            savedRecordId = entity.id,
            variant = variant
        )
    }

    fun closeViewer() {
        _viewerPayload.value = null
    }

    fun saveViewerItem() {
        val payload = _viewerPayload.value ?: return
        if (payload.isAlreadySaved) {
            emitMessage("Media ini sudah tersimpan di Galeri.")
            return
        }
        val item = StatusItem(
            uri = payload.uri,
            fileName = payload.fileName,
            mimeType = payload.mimeType,
            mediaType = payload.mediaType,
            sizeBytes = payload.sizeBytes,
            lastModified = payload.timestamp,
            variant = payload.variant,
            isSaved = false
        )
        saveStatusItem(item)
    }

    fun shareViewerItem() {
        val payload = _viewerPayload.value ?: return
        runCatching {
            mediaStoreHelper.shareMedia(payload.uri, payload.mimeType)
        }.onFailure {
            emitMessage("Tidak dapat membuka menu bagikan.")
        }
    }

    fun repostViewerItem() {
        val payload = _viewerPayload.value ?: return
        runCatching {
            mediaStoreHelper.repostToWhatsApp(payload.uri, payload.mimeType, payload.variant)
        }.onFailure {
            emitMessage("WhatsApp tidak ditemukan di perangkat.")
        }
    }

    fun deleteViewerItem(deleteFromGallery: Boolean) {
        val id = _viewerPayload.value?.savedRecordId ?: return
        val entity = savedState.value.allItems.firstOrNull { it.id == id } ?: return
        deleteSingleSaved(entity, deleteFromGallery)
    }

    fun shareSavedItem(entity: SavedMediaEntity) {
        runCatching {
            mediaStoreHelper.shareMedia(Uri.parse(entity.savedUri), entity.mimeType)
        }.onFailure {
            emitMessage("File tidak lagi tersedia di perangkat.")
        }
    }

    fun openExternalUrl(url: String) {
        mediaStoreHelper.openExternalUrl(url)
    }

    private fun updateViewerSavedState(originalUri: Uri, savedUri: Uri, recordId: Long) {
        _viewerPayload.update { payload ->
            if (payload != null && payload.uri == originalUri) {
                payload.copy(
                    uri = savedUri,
                    isAlreadySaved = true,
                    savedRecordId = recordId
                )
            } else {
                payload
            }
        }
    }

    private fun treeUriFor(settings: AppSettings, variant: WhatsAppVariant): String? {
        return when (variant) {
            WhatsAppVariant.STANDARD -> settings.waTreeUri
            WhatsAppVariant.BUSINESS -> settings.waBusinessTreeUri
        }
    }

    private fun emitMessage(message: String) {
        _messages.tryEmit(message)
    }

    class Factory(private val repository: StatusKuRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return MainViewModel(repository) as T
        }
    }
}
