package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.data.db.LinkHistoryEntity
import com.example.data.db.SavedMediaEntity
import com.example.data.media.MediaStoreHelper
import com.example.data.model.AnalyzedMedia
import com.example.data.model.AudioExtractResult
import com.example.data.model.BatchToolResult
import com.example.data.model.BgFillPreset
import com.example.data.model.BgRemoveEngine
import com.example.data.model.DownloadTaskState
import com.example.data.model.MainTab
import com.example.data.model.MediaDetailInfo
import com.example.data.model.MediaSortOption
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import com.example.data.model.PhotoCropRatio
import com.example.data.model.PhotoFormat
import com.example.data.model.PhotoResolutionPreset
import com.example.data.model.PhotoTargetSize
import com.example.data.model.QrTheme
import com.example.data.model.QuoteAlign
import com.example.data.model.QuoteFontSize
import com.example.data.model.QuoteTheme
import com.example.data.model.SavedFilter
import com.example.data.model.ScanFilter
import com.example.data.model.ScanPdfResult
import com.example.data.model.ScanSaveResult
import com.example.data.model.SelectedToolMedia
import com.example.data.model.SocialUiResult
import com.example.data.model.SplitVideoResult
import com.example.data.model.StatusFilter
import com.example.data.model.StatusItem
import com.example.data.model.StickerConfig
import com.example.data.model.StickerShape
import com.example.data.model.StudioTool
import com.example.data.model.ThemeMode
import com.example.data.model.ToolMode
import com.example.data.model.ToolProcessedResult
import com.example.data.model.VideoFormat
import com.example.data.model.VideoQualityPreset
import com.example.data.model.VideoTargetSize
import com.example.data.model.ViewerPayload
import com.example.data.model.ViewerSession
import com.example.data.model.WatermarkConfig
import com.example.data.model.WatermarkPosition
import com.example.data.model.WatermarkSize
import com.example.data.model.WhatsAppVariant
import com.example.data.network.SocialMediaExtractor
import com.example.data.prefs.AppSettings
import com.example.data.repository.StatusKuRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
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
    val sortOption: MediaSortOption = MediaSortOption.NEWEST,
    val searchQuery: String = "",
    val selectedKeys: Set<String> = emptySet(),
    val isSavingBatch: Boolean = false
) {
    val isSelectionMode: Boolean get() = selectedKeys.isNotEmpty()
    val unsavedCount: Int get() = items.count { !it.isSaved }
    val savedCount: Int get() = items.count { it.isSaved }
    val filteredItems: List<StatusItem>
        get() {
            val base = when (filter) {
                StatusFilter.ALL -> items
                StatusFilter.UNSAVED -> items.filter { !it.isSaved }
                StatusFilter.SAVED -> items.filter { it.isSaved }
                StatusFilter.PHOTO -> items.filter { it.mediaType == MediaType.PHOTO }
                StatusFilter.VIDEO -> items.filter { it.mediaType == MediaType.VIDEO }
            }
            val query = searchQuery.trim()
            val searched = if (query.isEmpty()) base else base.filter {
                it.fileName.contains(query, ignoreCase = true)
            }
            return when (sortOption) {
                MediaSortOption.NEWEST -> searched.sortedByDescending { it.lastModified }
                MediaSortOption.OLDEST -> searched.sortedBy { it.lastModified }
                MediaSortOption.LARGEST -> searched.sortedByDescending { it.sizeBytes }
                MediaSortOption.SMALLEST -> searched.sortedBy { it.sizeBytes }
                MediaSortOption.NAME -> searched.sortedBy { it.fileName.lowercase() }
            }
        }
}

data class SavedUiState(
    val allItems: List<SavedMediaEntity> = emptyList(),
    val filter: SavedFilter = SavedFilter.ALL,
    val sortOption: MediaSortOption = MediaSortOption.NEWEST,
    val searchQuery: String = "",
    val selectedIds: Set<Long> = emptySet()
) {
    val isSelectionMode: Boolean get() = selectedIds.isNotEmpty()
    val favoriteCount: Int get() = allItems.count { it.isFavorite }
    val compressedCount: Int get() = allItems.count { it.source == MediaSource.COMPRESSED.name }
    val convertedCount: Int get() = allItems.count { it.source == MediaSource.CONVERTED.name }
    val filteredItems: List<SavedMediaEntity>
        get() {
            val base = when (filter) {
                SavedFilter.ALL -> allItems
                SavedFilter.FAVORITE -> allItems.filter { it.isFavorite }
                SavedFilter.WA_STATUS -> allItems.filter {
                    it.source == MediaSource.WHATSAPP_STATUS.name ||
                        it.source == MediaSource.WHATSAPP_BUSINESS_STATUS.name
                }
                SavedFilter.SOCIAL -> allItems.filter { it.source == MediaSource.SOCIAL_DOWNLOAD.name }
                SavedFilter.COMPRESSED -> allItems.filter { it.source == MediaSource.COMPRESSED.name }
                SavedFilter.CONVERTED -> allItems.filter { it.source == MediaSource.CONVERTED.name }
                SavedFilter.STUDIO -> allItems.filter {
                    it.source == MediaSource.QUOTE_CREATED.name ||
                        it.source == MediaSource.WATERMARKED.name ||
                        it.source == MediaSource.AUDIO_EXTRACTED.name ||
                        it.source == MediaSource.QR_CREATED.name ||
                        it.source == MediaSource.STICKER_CREATED.name ||
                        it.source == MediaSource.BG_REMOVED.name ||
                        it.source == MediaSource.SCAN_CREATED.name
                }
                SavedFilter.IMPORTED -> allItems.filter { it.source == MediaSource.IMPORTED.name }
                SavedFilter.PHOTO -> allItems.filter { it.mediaType == MediaType.PHOTO.name }
                SavedFilter.VIDEO -> allItems.filter { it.mediaType == MediaType.VIDEO.name }
                SavedFilter.AUDIO -> allItems.filter { it.mediaType == MediaType.AUDIO.name }
            }
            val query = searchQuery.trim()
            val searched = if (query.isEmpty()) base else base.filter {
                it.fileName.contains(query, ignoreCase = true)
            }
            return when (sortOption) {
                MediaSortOption.NEWEST -> searched.sortedByDescending { it.savedAt }
                MediaSortOption.OLDEST -> searched.sortedBy { it.savedAt }
                MediaSortOption.LARGEST -> searched.sortedByDescending { it.sizeBytes }
                MediaSortOption.SMALLEST -> searched.sortedBy { it.sizeBytes }
                MediaSortOption.NAME -> searched.sortedBy { it.fileName.lowercase() }
            }
        }
    val totalSizeBytes: Long get() = allItems.sumOf { it.sizeBytes.coerceAtLeast(0L) }
}

data class ToolsUiState(
    val mode: ToolMode = ToolMode.COMPRESS,
    val selectedMedia: SelectedToolMedia? = null,
    val photoQuality: Int = 70,
    val photoResolution: PhotoResolutionPreset = PhotoResolutionPreset.STANDARD_1280,
    val photoFormat: PhotoFormat = PhotoFormat.JPG,
    val photoTargetSize: PhotoTargetSize = PhotoTargetSize.NONE,
    val videoQualityPreset: VideoQualityPreset = VideoQualityPreset.BALANCED,
    val videoTargetSize: VideoTargetSize = VideoTargetSize.NONE,
    val videoFormat: VideoFormat = VideoFormat.MP4_H264,
    val cropRatio: PhotoCropRatio = PhotoCropRatio.ORIGINAL,
    val rotateDegrees: Int = 0,
    val flipHorizontal: Boolean = false,
    val stripExif: Boolean = true,
    val estimatedPhotoBytes: Long = 0L,
    val isEstimating: Boolean = false,
    val isProcessing: Boolean = false,
    val progress: Float = 0f,
    val progressLabel: String = "",
    val errorMessage: String? = null,
    val lastResult: ToolProcessedResult? = null,
    val splitResult: SplitVideoResult? = null,
    val batchUris: List<Uri> = emptyList(),
    val isBatchProcessing: Boolean = false,
    val batchProgress: Float = 0f,
    val batchProgressText: String = "",
    val batchResult: BatchToolResult? = null
)

data class StudioUiState(
    val activeTool: StudioTool = StudioTool.DIRECT_CHAT,
    // Direct WA
    val countryCode: String = "62",
    val phoneNumber: String = "",
    val directMessage: String = "",
    val directVariant: WhatsAppVariant = WhatsAppVariant.STANDARD,
    // Quote 9:16
    val quoteText: String = "",
    val quoteAuthor: String = "",
    val quoteTheme: QuoteTheme = QuoteTheme.EMERALD,
    val quoteAlign: QuoteAlign = QuoteAlign.CENTER,
    val quoteFontSize: QuoteFontSize = QuoteFontSize.MEDIUM,
    val isSavingQuote: Boolean = false,
    val lastQuoteResult: ToolProcessedResult? = null,
    // Watermark Batch
    val watermarkUris: List<Uri> = emptyList(),
    val watermarkConfig: WatermarkConfig = WatermarkConfig(text = "@statusku"),
    val isWatermarking: Boolean = false,
    val watermarkProgress: Float = 0f,
    val watermarkProgressText: String = "",
    val watermarkResult: BatchToolResult? = null,
    // Audio Extract
    val audioSourceVideo: SelectedToolMedia? = null,
    val isExtractingAudio: Boolean = false,
    val audioProgress: Float = 0f,
    val audioError: String? = null,
    val lastAudioResult: AudioExtractResult? = null,
    // QR Code Maker
    val qrLinkInput: String = "",
    val qrLabelInput: String = "",
    val qrTheme: QrTheme = QrTheme.CLASSIC,
    val qrIncludeCardFrame: Boolean = true,
    val isSavingQr: Boolean = false,
    val lastQrResult: ToolProcessedResult? = null,
    // Sticker WA Ekspres
    val stickerSourceUri: Uri? = null,
    val stickerConfig: StickerConfig = StickerConfig(),
    val isSavingSticker: Boolean = false,
    val lastStickerResult: ToolProcessedResult? = null,
    // Penghapus Background
    val bgSourceUri: Uri? = null,
    val bgEngine: BgRemoveEngine = BgRemoveEngine.AUTO_MLKIT,
    val bgTolerance: Int = 42,
    val bgFillPreset: BgFillPreset = BgFillPreset.TRANSPARENT,
    val bgCutoutBitmap: Bitmap? = null,
    val isRemovingBg: Boolean = false,
    val isSavingBg: Boolean = false,
    val bgError: String? = null,
    val lastBgResult: ToolProcessedResult? = null,
    // CamScanner
    val scanPhotoUris: List<Uri> = emptyList(),
    val scanFilter: ScanFilter = ScanFilter.MAGIC,
    val scanRotationDeg: Int = 0,
    val scanExportPdf: Boolean = true,
    val isScanningProcessing: Boolean = false,
    val scanProgress: Float = 0f,
    val scanProgressText: String = "",
    val lastScanResult: ScanSaveResult? = null
)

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
    private val _savedSort = MutableStateFlow(MediaSortOption.NEWEST)
    private val _savedSearchQuery = MutableStateFlow("")
    private val _selectedSavedIds = MutableStateFlow<Set<Long>>(emptySet())

    val savedState: StateFlow<SavedUiState> = combine(
        repository.savedMedia,
        _savedFilter,
        _savedSort,
        _savedSearchQuery,
        _selectedSavedIds
    ) { items, filter, sort, query, selectedIds ->
        val validIds = items.map { it.id }.toSet()
        SavedUiState(
            allItems = items,
            filter = filter,
            sortOption = sort,
            searchQuery = query,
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

    private val _viewerSession = MutableStateFlow<ViewerSession?>(null)
    val viewerSession: StateFlow<ViewerSession?> = _viewerSession.asStateFlow()

    private val _showSettings = MutableStateFlow(false)
    val showSettings: StateFlow<Boolean> = _showSettings.asStateFlow()

    private val _toolsState = MutableStateFlow(ToolsUiState())
    val toolsState: StateFlow<ToolsUiState> = _toolsState.asStateFlow()

    private val _studioState = MutableStateFlow(StudioUiState())
    val studioState: StateFlow<StudioUiState> = _studioState.asStateFlow()

    private val _cacheSizeBytes = MutableStateFlow(0L)
    val cacheSizeBytes: StateFlow<Long> = _cacheSizeBytes.asStateFlow()

    private val _messages = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val messages: SharedFlow<String> = _messages.asSharedFlow()

    private var savedKeysCache: Set<String> = emptySet()
    private var analyzeJob: Job? = null
    private var downloadJob: Job? = null
    private var toolProcessJob: Job? = null
    private var batchProcessJob: Job? = null
    private var watermarkJob: Job? = null
    private var audioExtractJob: Job? = null
    private var bgRemoveJob: Job? = null
    private var scanJob: Job? = null
    private var estimateJob: Job? = null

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
        if (visible) {
            refreshCacheSize()
        }
    }

    fun refreshCacheSize() {
        viewModelScope.launch {
            _cacheSizeBytes.value = repository.getCacheSizeBytes()
        }
    }

    fun clearAppCache() {
        viewModelScope.launch {
            val freed = repository.clearAppCache()
            _cacheSizeBytes.value = repository.getCacheSizeBytes()
            emitMessage(
                if (freed > 0L) "Cache dibersihkan (${MediaStoreHelper.formatFileSize(freed)})."
                else "Cache sudah bersih."
            )
        }
    }

    fun cleanupMissingSavedEntries() {
        viewModelScope.launch {
            val removed = repository.cleanupMissingSavedEntries()
            emitMessage(
                if (removed > 0) "$removed entri file yang hilang berhasil dibersihkan."
                else "Semua file tersimpan masih tersedia di Galeri."
            )
        }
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

    fun setStatusSort(option: MediaSortOption) {
        _statusState.update { it.copy(sortOption = option) }
    }

    fun setStatusSearchQuery(query: String) {
        _statusState.update { it.copy(searchQuery = query) }
    }

    fun saveAllUnsavedStatuses() {
        val targets = _statusState.value.items.filter { !it.isSaved }
        if (targets.isEmpty() || _statusState.value.isSavingBatch) {
            emitMessage("Semua status sudah tersimpan.")
            return
        }
        viewModelScope.launch {
            _statusState.update { it.copy(isSavingBatch = true) }
            var successCount = 0
            targets.forEach { item ->
                if (repository.saveStatusItem(item).isSuccess) {
                    successCount++
                }
            }
            _statusState.update { it.copy(isSavingBatch = false) }
            emitMessage("$successCount status baru berhasil disimpan ke Galeri!")
        }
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
        if (value.isBlank()) {
            analyzeJob?.cancel()
            analyzeJob = null
            if (_socialResult.value !is SocialUiResult.Idle) {
                _socialResult.value = SocialUiResult.Idle
            }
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
        analyzeJob?.cancel()
        analyzeJob = viewModelScope.launch {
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

    fun setSavedSort(option: MediaSortOption) {
        _savedSort.value = option
    }

    fun setSavedSearchQuery(query: String) {
        _savedSearchQuery.value = query
    }

    fun toggleSavedFavorite(entity: SavedMediaEntity) {
        viewModelScope.launch {
            val next = !entity.isFavorite
            repository.setSavedFavorite(entity.id, next)
            _viewerSession.update { session ->
                session?.copy(
                    items = session.items.map { item ->
                        if (item.savedRecordId == entity.id) item.copy(isFavorite = next) else item
                    }
                )
            }
            emitMessage(if (next) "Ditambahkan ke Favorit." else "Dihapus dari Favorit.")
        }
    }

    fun sendMediaToTools(uri: Uri, mode: ToolMode = ToolMode.COMPRESS) {
        _viewerSession.value = null
        _selectedSavedIds.value = emptySet()
        _toolsState.update { it.copy(mode = mode, errorMessage = null, lastResult = null) }
        _currentTab.value = MainTab.TOOLS
        onToolMediaPicked(uri)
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
            _viewerSession.update { session ->
                if (session == null) return@update null
                val remaining = session.items.filterNot { it.savedRecordId == entity.id }
                if (remaining.isEmpty()) null
                else session.copy(
                    items = remaining,
                    currentIndex = session.currentIndex.coerceIn(0, remaining.lastIndex)
                )
            }
            emitMessage("Media dihapus.")
        }
    }

    fun openStatusViewer(item: StatusItem) {
        val list = statusState.value.filteredItems
        val payloads = list.map { status ->
            ViewerPayload(
                uri = status.uri,
                fileName = status.fileName,
                mimeType = status.mimeType,
                mediaType = status.mediaType,
                sizeBytes = status.sizeBytes,
                sourceLabel = status.variant.label,
                timestamp = status.lastModified,
                isAlreadySaved = status.isSaved,
                variant = status.variant
            )
        }
        val startIndex = list.indexOfFirst { it.uri == item.uri }.coerceAtLeast(0)
        if (payloads.isNotEmpty()) {
            _viewerSession.value = ViewerSession(items = payloads, currentIndex = startIndex)
        }
    }

    fun openSavedViewer(entity: SavedMediaEntity) {
        val list = savedState.value.filteredItems
        val payloads = list.map { saved -> saved.toViewerPayload() }
        val startIndex = list.indexOfFirst { it.id == entity.id }.coerceAtLeast(0)
        if (payloads.isNotEmpty()) {
            _viewerSession.value = ViewerSession(items = payloads, currentIndex = startIndex)
        }
    }

    private fun SavedMediaEntity.toViewerPayload(): ViewerPayload {
        val type = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.PHOTO)
        val sourceLabel = when (source) {
            MediaSource.WHATSAPP_STATUS.name -> "Status WA"
            MediaSource.WHATSAPP_BUSINESS_STATUS.name -> "WA Business"
            MediaSource.SOCIAL_DOWNLOAD.name -> "Sosmed"
            MediaSource.COMPRESSED.name -> "Dikompres"
            MediaSource.CONVERTED.name -> "Dikonversi"
            MediaSource.QUOTE_CREATED.name -> "Quote 9:16"
            MediaSource.WATERMARKED.name -> "Watermark"
            MediaSource.AUDIO_EXTRACTED.name -> "Audio M4A"
            MediaSource.QR_CREATED.name -> "QR Code"
            MediaSource.STICKER_CREATED.name -> "Stiker WA"
            MediaSource.BG_REMOVED.name -> "Hapus BG"
            MediaSource.SCAN_CREATED.name -> "CamScanner"
            else -> "Diimpor"
        }
        val variant = if (source == MediaSource.WHATSAPP_BUSINESS_STATUS.name) {
            WhatsAppVariant.BUSINESS
        } else {
            WhatsAppVariant.STANDARD
        }
        return ViewerPayload(
            uri = Uri.parse(savedUri),
            fileName = fileName,
            mimeType = mimeType,
            mediaType = type,
            sizeBytes = sizeBytes,
            sourceLabel = sourceLabel,
            timestamp = savedAt,
            isAlreadySaved = true,
            savedRecordId = id,
            variant = variant,
            isFavorite = isFavorite
        )
    }

    fun updateViewerIndex(index: Int) {
        _viewerSession.update { session ->
            if (session == null || session.items.isEmpty()) session
            else session.copy(currentIndex = index.coerceIn(0, session.items.lastIndex))
        }
    }

    suspend fun loadViewerDetail(payload: ViewerPayload): MediaDetailInfo {
        return repository.readMediaDetail(payload)
    }

    fun toggleViewerFavorite() {
        val payload = _viewerSession.value?.activeItem ?: return
        val id = payload.savedRecordId ?: return
        val next = !payload.isFavorite
        viewModelScope.launch {
            repository.setSavedFavorite(id, next)
            _viewerSession.update { session ->
                session?.copy(
                    items = session.items.map { item ->
                        if (item.savedRecordId == id) item.copy(isFavorite = next) else item
                    }
                )
            }
            emitMessage(if (next) "Ditambahkan ke Favorit." else "Dihapus dari Favorit.")
        }
    }

    fun closeViewer() {
        _viewerSession.value = null
    }

    fun saveViewerItem() {
        val payload = _viewerSession.value?.activeItem ?: return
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
        val payload = _viewerSession.value?.activeItem ?: return
        runCatching {
            mediaStoreHelper.shareMedia(payload.uri, payload.mimeType)
        }.onFailure {
            emitMessage("Tidak dapat membuka menu bagikan.")
        }
    }

    fun repostViewerItem() {
        val payload = _viewerSession.value?.activeItem ?: return
        runCatching {
            mediaStoreHelper.repostToWhatsApp(payload.uri, payload.mimeType, payload.variant)
        }.onFailure {
            emitMessage("WhatsApp tidak ditemukan di perangkat.")
        }
    }

    fun deleteViewerItem(deleteFromGallery: Boolean) {
        val id = _viewerSession.value?.activeItem?.savedRecordId ?: return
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
        _viewerSession.update { session ->
            session?.copy(
                items = session.items.map { payload ->
                    if (payload.uri == originalUri) {
                        payload.copy(
                            uri = savedUri,
                            isAlreadySaved = true,
                            savedRecordId = recordId
                        )
                    } else {
                        payload
                    }
                }
            )
        }
    }

    private fun treeUriFor(settings: AppSettings, variant: WhatsAppVariant): String? {
        return when (variant) {
            WhatsAppVariant.STANDARD -> settings.waTreeUri
            WhatsAppVariant.BUSINESS -> settings.waBusinessTreeUri
        }
    }

    fun setToolMode(mode: ToolMode) {
        _toolsState.update {
            it.copy(
                mode = mode,
                errorMessage = null,
                lastResult = null,
                splitResult = null,
                batchResult = null
            )
        }
        schedulePhotoEstimate()
    }

    fun onToolMediaPicked(uri: Uri) {
        viewModelScope.launch {
            _toolsState.update {
                it.copy(
                    errorMessage = null,
                    lastResult = null,
                    splitResult = null,
                    batchUris = emptyList(),
                    batchResult = null
                )
            }
            repository.inspectToolMedia(uri)
                .onSuccess { media ->
                    val defaultPhotoFormat = when {
                        media.currentExtension == "PNG" -> PhotoFormat.JPG
                        media.currentExtension == "WEBP" -> PhotoFormat.JPG
                        else -> PhotoFormat.WEBP
                    }
                    _toolsState.update {
                        it.copy(
                            selectedMedia = media,
                            photoFormat = if (it.mode == ToolMode.CONVERT) defaultPhotoFormat else PhotoFormat.JPG,
                            cropRatio = PhotoCropRatio.ORIGINAL,
                            rotateDegrees = 0,
                            flipHorizontal = false,
                            errorMessage = null,
                            lastResult = null,
                            splitResult = null,
                            estimatedPhotoBytes = 0L
                        )
                    }
                    schedulePhotoEstimate()
                }
                .onFailure {
                    emitMessage("Gagal membaca file media yang dipilih.")
                }
        }
    }

    fun clearToolMedia() {
        estimateJob?.cancel()
        _toolsState.update {
            it.copy(
                selectedMedia = null,
                estimatedPhotoBytes = 0L,
                isEstimating = false,
                cropRatio = PhotoCropRatio.ORIGINAL,
                rotateDegrees = 0,
                flipHorizontal = false,
                errorMessage = null,
                lastResult = null,
                splitResult = null
            )
        }
    }

    fun onBatchPhotosPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        estimateJob?.cancel()
        _toolsState.update {
            it.copy(
                selectedMedia = null,
                batchUris = uris,
                batchResult = null,
                lastResult = null,
                splitResult = null,
                errorMessage = null,
                estimatedPhotoBytes = 0L,
                isEstimating = false
            )
        }
    }

    fun clearBatchPhotos() {
        batchProcessJob?.cancel()
        _toolsState.update {
            it.copy(
                batchUris = emptyList(),
                isBatchProcessing = false,
                batchProgress = 0f,
                batchProgressText = "",
                batchResult = null
            )
        }
    }

    fun setPhotoQuality(quality: Int) {
        _toolsState.update {
            it.copy(
                photoQuality = quality.coerceIn(10, 100),
                photoTargetSize = PhotoTargetSize.NONE,
                errorMessage = null,
                lastResult = null
            )
        }
        schedulePhotoEstimate()
    }

    fun setPhotoResolution(preset: PhotoResolutionPreset) {
        _toolsState.update { it.copy(photoResolution = preset, errorMessage = null, lastResult = null) }
        schedulePhotoEstimate()
    }

    fun setPhotoFormat(format: PhotoFormat) {
        _toolsState.update {
            val nextTarget = if (!format.supportsQuality) PhotoTargetSize.NONE else it.photoTargetSize
            it.copy(
                photoFormat = format,
                photoTargetSize = nextTarget,
                errorMessage = null,
                lastResult = null
            )
        }
        schedulePhotoEstimate()
    }

    fun setPhotoTargetSize(target: PhotoTargetSize) {
        _toolsState.update {
            val nextFormat = if (target != PhotoTargetSize.NONE && !it.photoFormat.supportsQuality) {
                PhotoFormat.JPG
            } else {
                it.photoFormat
            }
            it.copy(
                photoTargetSize = target,
                photoFormat = nextFormat,
                errorMessage = null,
                lastResult = null
            )
        }
        schedulePhotoEstimate()
    }

    fun setVideoQualityPreset(preset: VideoQualityPreset) {
        _toolsState.update {
            it.copy(
                videoQualityPreset = preset,
                videoTargetSize = VideoTargetSize.NONE,
                errorMessage = null,
                lastResult = null
            )
        }
    }

    fun setVideoTargetSize(target: VideoTargetSize) {
        _toolsState.update {
            it.copy(
                videoTargetSize = target,
                errorMessage = null,
                lastResult = null
            )
        }
    }

    fun setVideoFormat(format: VideoFormat) {
        _toolsState.update { it.copy(videoFormat = format, errorMessage = null, lastResult = null) }
    }

    fun setPhotoCropRatio(ratio: PhotoCropRatio) {
        _toolsState.update { it.copy(cropRatio = ratio, errorMessage = null, lastResult = null) }
        schedulePhotoEstimate()
    }

    fun rotatePhoto90() {
        _toolsState.update {
            it.copy(
                rotateDegrees = (it.rotateDegrees + 90) % 360,
                errorMessage = null,
                lastResult = null
            )
        }
        schedulePhotoEstimate()
    }

    fun toggleFlipPhoto() {
        _toolsState.update {
            it.copy(
                flipHorizontal = !it.flipHorizontal,
                errorMessage = null,
                lastResult = null
            )
        }
        schedulePhotoEstimate()
    }

    fun resetPhotoTransform() {
        _toolsState.update {
            it.copy(
                cropRatio = PhotoCropRatio.ORIGINAL,
                rotateDegrees = 0,
                flipHorizontal = false,
                errorMessage = null,
                lastResult = null
            )
        }
        schedulePhotoEstimate()
    }

    fun setStripExif(strip: Boolean) {
        _toolsState.update { it.copy(stripExif = strip, errorMessage = null, lastResult = null) }
    }

    private fun schedulePhotoEstimate() {
        estimateJob?.cancel()
        val state = _toolsState.value
        val media = state.selectedMedia
        if (media == null || media.mediaType != MediaType.PHOTO) {
            _toolsState.update { it.copy(estimatedPhotoBytes = 0L, isEstimating = false) }
            return
        }
        val effectiveFormat = when (state.mode) {
            ToolMode.COMPRESS -> if (state.photoTargetSize != PhotoTargetSize.NONE && !state.photoFormat.supportsQuality) {
                PhotoFormat.JPG
            } else {
                PhotoFormat.JPG
            }
            ToolMode.CONVERT -> state.photoFormat
            ToolMode.EDIT_SPLIT -> state.photoFormat
        }
        val effectiveRes = when (state.mode) {
            ToolMode.COMPRESS -> state.photoResolution
            ToolMode.CONVERT -> PhotoResolutionPreset.ORIGINAL
            ToolMode.EDIT_SPLIT -> state.photoResolution
        }
        val effectiveTarget = if (state.mode == ToolMode.CONVERT && !state.photoFormat.supportsQuality) {
            null
        } else {
            state.photoTargetSize.maxBytes
        }

        estimateJob = viewModelScope.launch {
            _toolsState.update { it.copy(isEstimating = true) }
            delay(180L)
            val est = repository.estimatePhotoSizeBytes(
                uri = media.uri,
                quality = state.photoQuality,
                resolutionPreset = effectiveRes,
                format = effectiveFormat,
                targetSizeBytes = effectiveTarget,
                cropRatio = if (state.mode == ToolMode.EDIT_SPLIT) state.cropRatio else PhotoCropRatio.ORIGINAL,
                extraRotateDegrees = if (state.mode == ToolMode.EDIT_SPLIT) state.rotateDegrees else 0,
                flipHorizontal = if (state.mode == ToolMode.EDIT_SPLIT) state.flipHorizontal else false
            )
            _toolsState.update { it.copy(estimatedPhotoBytes = est, isEstimating = false) }
        }
    }

    fun runToolProcess() {
        val state = _toolsState.value
        val media = state.selectedMedia ?: run {
            emitMessage("Pilih foto atau video terlebih dahulu.")
            return
        }
        if (state.isProcessing) return

        if (media.mediaType == MediaType.VIDEO && state.mode == ToolMode.EDIT_SPLIT) {
            runVideoSplit()
            return
        }

        toolProcessJob = viewModelScope.launch {
            _toolsState.update {
                it.copy(
                    isProcessing = true,
                    progress = if (media.mediaType == MediaType.VIDEO) 0.02f else -1f,
                    progressLabel = when (state.mode) {
                        ToolMode.COMPRESS -> "Sedang mengompres…"
                        ToolMode.CONVERT -> "Sedang mengonversi…"
                        ToolMode.EDIT_SPLIT -> "Menyimpan hasil edit…"
                    },
                    errorMessage = null,
                    lastResult = null,
                    splitResult = null
                )
            }
            try {
                val outcome = if (media.mediaType == MediaType.PHOTO) {
                    val effectiveFormat = when (state.mode) {
                        ToolMode.COMPRESS -> PhotoFormat.JPG
                        ToolMode.CONVERT, ToolMode.EDIT_SPLIT -> state.photoFormat
                    }
                    val effectiveRes = when (state.mode) {
                        ToolMode.COMPRESS, ToolMode.EDIT_SPLIT -> state.photoResolution
                        ToolMode.CONVERT -> PhotoResolutionPreset.ORIGINAL
                    }
                    val effectiveTarget = if (state.mode == ToolMode.CONVERT && !effectiveFormat.supportsQuality) {
                        null
                    } else {
                        state.photoTargetSize.maxBytes
                    }
                    repository.processToolPhoto(
                        source = media,
                        mode = state.mode,
                        quality = state.photoQuality,
                        resolutionPreset = effectiveRes,
                        targetFormat = effectiveFormat,
                        targetSizeBytes = effectiveTarget,
                        cropRatio = if (state.mode == ToolMode.EDIT_SPLIT) state.cropRatio else PhotoCropRatio.ORIGINAL,
                        extraRotateDegrees = if (state.mode == ToolMode.EDIT_SPLIT) state.rotateDegrees else 0,
                        flipHorizontal = if (state.mode == ToolMode.EDIT_SPLIT) state.flipHorizontal else false,
                        stripExif = state.stripExif
                    )
                } else {
                    val targetVideoFormat = if (state.mode == ToolMode.COMPRESS) {
                        VideoFormat.MP4_H264
                    } else {
                        state.videoFormat
                    }
                    repository.processToolVideo(
                        source = media,
                        mode = state.mode,
                        qualityPreset = state.videoQualityPreset,
                        targetFormat = targetVideoFormat,
                        targetSizeBytes = if (state.mode == ToolMode.COMPRESS) state.videoTargetSize.maxBytes else null,
                        onProgress = { progress ->
                            _toolsState.update { current ->
                                if (current.isProcessing) current.copy(progress = progress) else current
                            }
                        }
                    )
                }

                outcome
                    .onSuccess { processed ->
                        _toolsState.update {
                            it.copy(
                                isProcessing = false,
                                progress = 1f,
                                progressLabel = "",
                                lastResult = processed,
                                errorMessage = null
                            )
                        }
                        val actionWord = when (state.mode) {
                            ToolMode.COMPRESS -> "dikompres"
                            ToolMode.CONVERT -> "dikonversi"
                            ToolMode.EDIT_SPLIT -> "diedit"
                        }
                        emitMessage("Media berhasil $actionWord & disimpan ke Galeri!")
                    }
                    .onFailure { err ->
                        _toolsState.update {
                            it.copy(
                                isProcessing = false,
                                progress = 0f,
                                progressLabel = "",
                                errorMessage = err.localizedMessage ?: "Gagal memproses media."
                            )
                        }
                    }
            } catch (_: CancellationException) {
                _toolsState.update {
                    it.copy(isProcessing = false, progress = 0f, progressLabel = "", errorMessage = null)
                }
                emitMessage("Proses dibatalkan.")
            }
        }
    }

    fun runVideoSplit() {
        val state = _toolsState.value
        val media = state.selectedMedia ?: return
        if (media.mediaType != MediaType.VIDEO || state.isProcessing) return

        toolProcessJob = viewModelScope.launch {
            _toolsState.update {
                it.copy(
                    isProcessing = true,
                    progress = 0.01f,
                    progressLabel = "Memotong video per 30 detik…",
                    errorMessage = null,
                    lastResult = null,
                    splitResult = null
                )
            }
            try {
                val res = repository.splitToolVideo(
                    source = media,
                    segmentDurationMs = 30_000L,
                    onProgress = { progress, currentPart, totalParts ->
                        _toolsState.update { current ->
                            if (current.isProcessing) {
                                current.copy(
                                    progress = progress,
                                    progressLabel = "Memotong bagian $currentPart dari $totalParts…"
                                )
                            } else current
                        }
                    }
                )
                res.onSuccess { splitRes ->
                    _toolsState.update {
                        it.copy(
                            isProcessing = false,
                            progress = 1f,
                            progressLabel = "",
                            splitResult = splitRes,
                            errorMessage = null
                        )
                    }
                    emitMessage("Video berhasil dipotong menjadi ${splitRes.segmentCount} bagian!")
                }.onFailure { err ->
                    _toolsState.update {
                        it.copy(
                            isProcessing = false,
                            progress = 0f,
                            progressLabel = "",
                            errorMessage = err.localizedMessage ?: "Gagal memotong video."
                        )
                    }
                }
            } catch (_: CancellationException) {
                _toolsState.update {
                    it.copy(isProcessing = false, progress = 0f, progressLabel = "", errorMessage = null)
                }
                emitMessage("Pemotongan video dibatalkan.")
            }
        }
    }

    fun runBatchPhotoProcess() {
        val state = _toolsState.value
        if (state.batchUris.isEmpty() || state.isBatchProcessing) return

        batchProcessJob = viewModelScope.launch {
            val effectiveFormat = if (state.mode == ToolMode.CONVERT) state.photoFormat else PhotoFormat.JPG
            val effectiveTarget = if (state.mode == ToolMode.CONVERT && !effectiveFormat.supportsQuality) {
                null
            } else {
                state.photoTargetSize.maxBytes
            }
            _toolsState.update {
                it.copy(
                    isBatchProcessing = true,
                    batchProgress = 0f,
                    batchProgressText = "Menyiapkan ${state.batchUris.size} foto…",
                    batchResult = null,
                    errorMessage = null
                )
            }
            try {
                val res = repository.processBatchPhotos(
                    uris = state.batchUris,
                    mode = state.mode,
                    quality = state.photoQuality,
                    resolutionPreset = state.photoResolution,
                    targetFormat = effectiveFormat,
                    targetSizeBytes = effectiveTarget,
                    stripExif = state.stripExif,
                    onProgress = { done, total, name ->
                        val frac = if (total > 0) done.toFloat() / total.toFloat() else 0f
                        _toolsState.update { current ->
                            if (current.isBatchProcessing) {
                                current.copy(
                                    batchProgress = frac,
                                    batchProgressText = "$done/$total • $name"
                                )
                            } else current
                        }
                    }
                )
                _toolsState.update {
                    it.copy(
                        isBatchProcessing = false,
                        batchProgress = 1f,
                        batchProgressText = "",
                        batchResult = res
                    )
                }
                emitMessage("${res.successCount} dari ${res.totalCount} foto selesai diproses & disimpan!")
            } catch (_: CancellationException) {
                _toolsState.update {
                    it.copy(isBatchProcessing = false, batchProgress = 0f, batchProgressText = "")
                }
                emitMessage("Proses batch dibatalkan.")
            }
        }
    }

    fun cancelBatchProcess() {
        batchProcessJob?.cancel()
        batchProcessJob = null
        _toolsState.update {
            it.copy(isBatchProcessing = false, batchProgress = 0f, batchProgressText = "")
        }
    }

    fun cancelToolProcess() {
        toolProcessJob?.cancel()
        toolProcessJob = null
        _toolsState.update { it.copy(isProcessing = false, progress = 0f, progressLabel = "") }
    }

    fun openToolResultViewer() {
        val result = _toolsState.value.lastResult ?: return
        openProcessedItemViewer(result)
    }

    fun openProcessedItemViewer(result: ToolProcessedResult) {
        val sourceLabel = when (result.mode) {
            ToolMode.COMPRESS -> "Dikompres"
            ToolMode.CONVERT -> "Dikonversi"
            ToolMode.EDIT_SPLIT -> result.outputFormatLabel
        }
        val payload = ViewerPayload(
            uri = result.savedUri,
            fileName = result.fileName,
            mimeType = result.mimeType,
            mediaType = result.mediaType,
            sizeBytes = result.outputSizeBytes,
            sourceLabel = sourceLabel,
            timestamp = System.currentTimeMillis(),
            isAlreadySaved = true,
            savedRecordId = result.savedRecordId,
            variant = WhatsAppVariant.STANDARD
        )
        _viewerSession.value = ViewerSession(items = listOf(payload), currentIndex = 0)
    }

    fun shareToolResult() {
        val result = _toolsState.value.lastResult ?: return
        shareProcessedItem(result)
    }

    fun shareProcessedItem(result: ToolProcessedResult) {
        runCatching {
            mediaStoreHelper.shareMedia(result.savedUri, result.mimeType)
        }.onFailure {
            emitMessage("Tidak dapat membuka menu bagikan.")
        }
    }

    fun repostToolResult() {
        val result = _toolsState.value.lastResult ?: return
        repostProcessedItem(result)
    }

    fun repostProcessedItem(result: ToolProcessedResult) {
        runCatching {
            mediaStoreHelper.repostToWhatsApp(result.savedUri, result.mimeType, WhatsAppVariant.STANDARD)
        }.onFailure {
            emitMessage("WhatsApp tidak ditemukan di perangkat.")
        }
    }

    // ---- Studio (Tahap 4) ----

    fun setStudioTool(tool: StudioTool) {
        _studioState.update { it.copy(activeTool = tool) }
    }

    fun setDirectCountryCode(code: String) {
        val clean = code.filter { it.isDigit() }.take(4)
        _studioState.update { it.copy(countryCode = clean) }
    }

    fun setDirectPhoneNumber(phone: String) {
        _studioState.update { it.copy(phoneNumber = phone) }
    }

    fun setDirectMessage(message: String) {
        _studioState.update { it.copy(directMessage = message) }
    }

    fun setDirectVariant(variant: WhatsAppVariant) {
        _studioState.update { it.copy(directVariant = variant) }
    }

    fun openDirectWhatsAppChat() {
        val s = _studioState.value
        val rawDigits = s.phoneNumber.filter { it.isDigit() }
        if (rawDigits.length < 6) {
            emitMessage("Masukkan nomor WhatsApp yang valid terlebih dahulu.")
            return
        }
        val cc = s.countryCode.filter { it.isDigit() }.ifBlank { "62" }
        val normalized = when {
            rawDigits.startsWith("0") -> cc + rawDigits.drop(1)
            rawDigits.startsWith(cc) -> rawDigits
            else -> cc + rawDigits
        }
        val opened = mediaStoreHelper.openDirectWhatsAppChat(normalized, s.directMessage, s.directVariant)
        if (!opened) {
            emitMessage("Tidak dapat membuka WhatsApp atau browser untuk nomor tersebut.")
        }
    }

    fun setQuoteText(text: String) {
        _studioState.update { it.copy(quoteText = text, lastQuoteResult = null) }
    }

    fun setQuoteAuthor(author: String) {
        _studioState.update { it.copy(quoteAuthor = author, lastQuoteResult = null) }
    }

    fun setQuoteTheme(theme: QuoteTheme) {
        _studioState.update { it.copy(quoteTheme = theme, lastQuoteResult = null) }
    }

    fun setQuoteAlign(align: QuoteAlign) {
        _studioState.update { it.copy(quoteAlign = align, lastQuoteResult = null) }
    }

    fun setQuoteFontSize(size: QuoteFontSize) {
        _studioState.update { it.copy(quoteFontSize = size, lastQuoteResult = null) }
    }

    fun saveQuoteCard() {
        val s = _studioState.value
        if (s.quoteText.trim().isEmpty()) {
            emitMessage("Tulis teks status atau quote terlebih dahulu.")
            return
        }
        if (s.isSavingQuote) return
        viewModelScope.launch {
            _studioState.update { it.copy(isSavingQuote = true, lastQuoteResult = null) }
            repository.createQuoteCard(
                quoteText = s.quoteText,
                author = s.quoteAuthor,
                theme = s.quoteTheme,
                align = s.quoteAlign,
                fontSize = s.quoteFontSize
            ).onSuccess { res ->
                _studioState.update { it.copy(isSavingQuote = false, lastQuoteResult = res) }
                emitMessage("Kartu Quote 9:16 HD berhasil disimpan ke Galeri!")
            }.onFailure { err ->
                _studioState.update { it.copy(isSavingQuote = false) }
                emitMessage(err.localizedMessage ?: "Gagal menyimpan kartu quote.")
            }
        }
    }

    fun onWatermarkPhotosPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        _studioState.update { it.copy(watermarkUris = uris, watermarkResult = null) }
    }

    fun clearWatermarkPhotos() {
        watermarkJob?.cancel()
        _studioState.update {
            it.copy(
                watermarkUris = emptyList(),
                isWatermarking = false,
                watermarkProgress = 0f,
                watermarkProgressText = "",
                watermarkResult = null
            )
        }
    }

    fun updateWatermarkText(text: String) {
        _studioState.update { it.copy(watermarkConfig = it.watermarkConfig.copy(text = text), watermarkResult = null) }
    }

    fun updateWatermarkPosition(position: WatermarkPosition) {
        _studioState.update { it.copy(watermarkConfig = it.watermarkConfig.copy(position = position), watermarkResult = null) }
    }

    fun updateWatermarkSize(size: WatermarkSize) {
        _studioState.update { it.copy(watermarkConfig = it.watermarkConfig.copy(size = size), watermarkResult = null) }
    }

    fun updateWatermarkOpacity(opacity: Float) {
        _studioState.update { it.copy(watermarkConfig = it.watermarkConfig.copy(opacity = opacity.coerceIn(0.2f, 1f)), watermarkResult = null) }
    }

    fun updateWatermarkLightText(isLight: Boolean) {
        _studioState.update { it.copy(watermarkConfig = it.watermarkConfig.copy(isLightText = isLight), watermarkResult = null) }
    }

    fun updateWatermarkBackdrop(show: Boolean) {
        _studioState.update { it.copy(watermarkConfig = it.watermarkConfig.copy(showBackdrop = show), watermarkResult = null) }
    }

    fun runBatchWatermark() {
        val s = _studioState.value
        if (s.watermarkUris.isEmpty()) {
            emitMessage("Pilih foto terlebih dahulu.")
            return
        }
        if (s.watermarkConfig.text.trim().isEmpty()) {
            emitMessage("Masukkan teks watermark terlebih dahulu.")
            return
        }
        if (s.isWatermarking) return
        watermarkJob = viewModelScope.launch {
            _studioState.update {
                it.copy(
                    isWatermarking = true,
                    watermarkProgress = 0f,
                    watermarkProgressText = "0/${s.watermarkUris.size} foto…",
                    watermarkResult = null
                )
            }
            try {
                val res = repository.applyBatchWatermark(
                    uris = s.watermarkUris,
                    config = s.watermarkConfig,
                    onProgress = { done, total ->
                        _studioState.update { cur ->
                            if (cur.isWatermarking) {
                                cur.copy(
                                    watermarkProgress = if (total > 0) done.toFloat() / total.toFloat() else 0f,
                                    watermarkProgressText = "$done/$total foto selesai"
                                )
                            } else cur
                        }
                    }
                )
                _studioState.update {
                    it.copy(
                        isWatermarking = false,
                        watermarkProgress = 1f,
                        watermarkProgressText = "",
                        watermarkResult = res
                    )
                }
                emitMessage("${res.successCount} dari ${res.totalCount} foto berhasil diberi watermark!")
            } catch (_: CancellationException) {
                _studioState.update {
                    it.copy(isWatermarking = false, watermarkProgress = 0f, watermarkProgressText = "")
                }
                emitMessage("Proses watermark dibatalkan.")
            }
        }
    }

    fun cancelWatermark() {
        watermarkJob?.cancel()
        watermarkJob = null
        _studioState.update {
            it.copy(isWatermarking = false, watermarkProgress = 0f, watermarkProgressText = "")
        }
    }

    fun onAudioVideoPicked(uri: Uri) {
        viewModelScope.launch {
            _studioState.update { it.copy(audioError = null, lastAudioResult = null) }
            repository.inspectToolMedia(uri)
                .onSuccess { media ->
                    _studioState.update { it.copy(audioSourceVideo = media, audioError = null, lastAudioResult = null) }
                }
                .onFailure {
                    emitMessage("Gagal membaca file video.")
                }
        }
    }

    fun clearAudioVideo() {
        audioExtractJob?.cancel()
        _studioState.update {
            it.copy(
                audioSourceVideo = null,
                isExtractingAudio = false,
                audioProgress = 0f,
                audioError = null,
                lastAudioResult = null
            )
        }
    }

    fun runAudioExtraction() {
        val source = _studioState.value.audioSourceVideo ?: return
        if (_studioState.value.isExtractingAudio) return
        audioExtractJob = viewModelScope.launch {
            _studioState.update {
                it.copy(isExtractingAudio = true, audioProgress = 0.02f, audioError = null, lastAudioResult = null)
            }
            try {
                repository.extractAudioFromVideo(
                    source = source,
                    onProgress = { prog ->
                        _studioState.update { cur ->
                            if (cur.isExtractingAudio) cur.copy(audioProgress = prog) else cur
                        }
                    }
                ).onSuccess { res ->
                    _studioState.update {
                        it.copy(isExtractingAudio = false, audioProgress = 1f, lastAudioResult = res, audioError = null)
                    }
                    emitMessage("Audio M4A berhasil diekstrak & disimpan ke Music/StatusKu!")
                }.onFailure { err ->
                    _studioState.update {
                        it.copy(
                            isExtractingAudio = false,
                            audioProgress = 0f,
                            audioError = err.localizedMessage ?: "Gagal mengekstrak audio."
                        )
                    }
                }
            } catch (_: CancellationException) {
                _studioState.update { it.copy(isExtractingAudio = false, audioProgress = 0f) }
                emitMessage("Ekstraksi audio dibatalkan.")
            }
        }
    }

    fun cancelAudioExtraction() {
        audioExtractJob?.cancel()
        audioExtractJob = null
        _studioState.update { it.copy(isExtractingAudio = false, audioProgress = 0f) }
    }

    fun openAudioResult(result: AudioExtractResult) {
        val opened = mediaStoreHelper.openMediaExternally(result.savedUri, result.mimeType, "Putar Audio")
        if (!opened) {
            emitMessage("Tidak ditemukan pemutar audio di perangkat.")
        }
    }

    fun shareAudioResult(result: AudioExtractResult) {
        runCatching {
            mediaStoreHelper.shareMedia(result.savedUri, result.mimeType, "Bagikan Audio")
        }.onFailure {
            emitMessage("Tidak dapat membuka menu bagikan.")
        }
    }

    fun openAudioInViewer(result: AudioExtractResult) {
        val payload = ViewerPayload(
            uri = result.savedUri,
            fileName = result.fileName,
            mimeType = result.mimeType,
            mediaType = MediaType.AUDIO,
            sizeBytes = result.sizeBytes,
            sourceLabel = "Audio M4A",
            timestamp = System.currentTimeMillis(),
            isAlreadySaved = true,
            savedRecordId = result.savedRecordId,
            variant = WhatsAppVariant.STANDARD
        )
        _viewerSession.value = ViewerSession(items = listOf(payload), currentIndex = 0)
    }

    fun setQrLinkInput(link: String) {
        _studioState.update { it.copy(qrLinkInput = link, lastQrResult = null) }
    }

    fun setQrLabelInput(label: String) {
        _studioState.update { it.copy(qrLabelInput = label, lastQrResult = null) }
    }

    fun setQrTheme(theme: QrTheme) {
        _studioState.update { it.copy(qrTheme = theme, lastQrResult = null) }
    }

    fun setQrIncludeCardFrame(include: Boolean) {
        _studioState.update { it.copy(qrIncludeCardFrame = include, lastQrResult = null) }
    }

    fun saveQrCode() {
        val s = _studioState.value
        val link = s.qrLinkInput.trim()
        if (link.isEmpty()) {
            emitMessage("Masukkan tautan atau teks terlebih dahulu.")
            return
        }
        if (s.isSavingQr) return
        viewModelScope.launch {
            _studioState.update { it.copy(isSavingQr = true, lastQrResult = null) }
            repository.createQrCodeCard(
                rawLink = link,
                label = s.qrLabelInput,
                theme = s.qrTheme,
                includeCardFrame = s.qrIncludeCardFrame
            ).onSuccess { res ->
                _studioState.update { it.copy(isSavingQr = false, lastQrResult = res) }
                emitMessage("QR Code PNG berhasil disimpan ke Galeri!")
            }.onFailure { err ->
                _studioState.update { it.copy(isSavingQr = false) }
                emitMessage(err.localizedMessage ?: "Gagal menyimpan QR Code.")
            }
        }
    }

    // ---- Sticker WA Ekspres ----

    fun onStickerPhotoPicked(uri: Uri) {
        _studioState.update { it.copy(stickerSourceUri = uri, lastStickerResult = null) }
    }

    fun clearStickerPhoto() {
        _studioState.update { it.copy(stickerSourceUri = null, lastStickerResult = null) }
    }

    fun setStickerShape(shape: StickerShape) {
        _studioState.update {
            it.copy(stickerConfig = it.stickerConfig.copy(shape = shape), lastStickerResult = null)
        }
    }

    fun setStickerWhiteBorder(enabled: Boolean) {
        _studioState.update {
            it.copy(stickerConfig = it.stickerConfig.copy(whiteBorder = enabled), lastStickerResult = null)
        }
    }

    fun setStickerBorderWidth(px: Int) {
        _studioState.update {
            it.copy(stickerConfig = it.stickerConfig.copy(borderWidthPx = px.coerceIn(4, 24)), lastStickerResult = null)
        }
    }

    fun setStickerTopText(text: String) {
        _studioState.update {
            it.copy(stickerConfig = it.stickerConfig.copy(topText = text), lastStickerResult = null)
        }
    }

    fun setStickerBottomText(text: String) {
        _studioState.update {
            it.copy(stickerConfig = it.stickerConfig.copy(bottomText = text), lastStickerResult = null)
        }
    }

    suspend fun renderStickerPreview(uri: Uri, config: StickerConfig): Bitmap? {
        return repository.renderStickerPreview(uri, config).getOrNull()
    }

    fun saveSticker() {
        val s = _studioState.value
        val uri = s.stickerSourceUri ?: return
        if (s.isSavingSticker) return
        viewModelScope.launch {
            _studioState.update { it.copy(isSavingSticker = true, lastStickerResult = null) }
            repository.createSticker(uri, s.stickerConfig)
                .onSuccess { res ->
                    _studioState.update { it.copy(isSavingSticker = false, lastStickerResult = res) }
                    val kb = (res.outputSizeBytes / 1024L).coerceAtLeast(1L)
                    emitMessage("Stiker 512×512 WebP ($kb KB) berhasil disimpan!")
                }
                .onFailure { err ->
                    _studioState.update { it.copy(isSavingSticker = false) }
                    emitMessage(err.localizedMessage ?: "Gagal menyimpan stiker WebP.")
                }
        }
    }

    // ---- Penghapus Background ----

    fun onBgPhotoPicked(uri: Uri) {
        bgRemoveJob?.cancel()
        bgRemoveJob = null
        _studioState.update {
            it.copy(
                bgSourceUri = uri,
                bgCutoutBitmap = null,
                isRemovingBg = false,
                bgError = null,
                lastBgResult = null
            )
        }
        runBackgroundRemoval()
    }

    fun clearBgPhoto() {
        bgRemoveJob?.cancel()
        bgRemoveJob = null
        _studioState.update {
            it.copy(
                bgSourceUri = null,
                bgCutoutBitmap = null,
                isRemovingBg = false,
                bgError = null,
                lastBgResult = null
            )
        }
    }

    fun setBgEngine(engine: BgRemoveEngine) {
        bgRemoveJob?.cancel()
        bgRemoveJob = null
        _studioState.update { it.copy(bgEngine = engine, isRemovingBg = false, bgError = null, lastBgResult = null) }
        if (_studioState.value.bgSourceUri != null) {
            runBackgroundRemoval()
        }
    }

    fun setBgTolerance(tolerance: Int) {
        _studioState.update { it.copy(bgTolerance = tolerance.coerceIn(10, 95), lastBgResult = null) }
    }

    fun setBgFillPreset(preset: BgFillPreset) {
        _studioState.update { it.copy(bgFillPreset = preset, lastBgResult = null) }
    }

    fun runBackgroundRemoval() {
        val s = _studioState.value
        val uri = s.bgSourceUri ?: return
        bgRemoveJob?.cancel()
        bgRemoveJob = viewModelScope.launch {
            _studioState.update { it.copy(isRemovingBg = true, bgError = null, lastBgResult = null) }
            try {
                repository.removeBackgroundBitmap(uri, s.bgEngine, s.bgTolerance)
                    .onSuccess { cutout ->
                        _studioState.update {
                            it.copy(isRemovingBg = false, bgCutoutBitmap = cutout, bgError = null)
                        }
                    }
                    .onFailure { err ->
                        _studioState.update {
                            it.copy(
                                isRemovingBg = false,
                                bgCutoutBitmap = null,
                                bgError = err.localizedMessage ?: "Gagal menghapus background."
                            )
                        }
                    }
            } catch (_: CancellationException) {
                _studioState.update { it.copy(isRemovingBg = false) }
            }
        }
    }

    fun saveBgRemovedImage() {
        val s = _studioState.value
        val cutout = s.bgCutoutBitmap ?: return
        if (s.isSavingBg) return
        viewModelScope.launch {
            _studioState.update { it.copy(isSavingBg = true, lastBgResult = null) }
            repository.saveBackgroundCutout(cutout, s.bgFillPreset)
                .onSuccess { res ->
                    _studioState.update { it.copy(isSavingBg = false, lastBgResult = res) }
                    emitMessage("Gambar PNG tanpa background disimpan ke Galeri!")
                }
                .onFailure { err ->
                    _studioState.update { it.copy(isSavingBg = false) }
                    emitMessage(err.localizedMessage ?: "Gagal menyimpan hasil hapus background.")
                }
        }
    }

    fun sendBgResultToSticker(result: ToolProcessedResult) {
        _studioState.update {
            it.copy(
                activeTool = StudioTool.STICKER_MAKER,
                stickerSourceUri = result.savedUri,
                lastStickerResult = null
            )
        }
        emitMessage("Foto dikirim ke Stiker WA Ekspres!")
    }

    // ---- CamScanner ----

    fun onScanPhotosPicked(uris: List<Uri>) {
        if (uris.isEmpty()) return
        scanJob?.cancel()
        scanJob = null
        _studioState.update {
            it.copy(scanPhotoUris = uris, scanRotationDeg = 0, isScanningProcessing = false, lastScanResult = null)
        }
    }

    fun clearScanPhotos() {
        scanJob?.cancel()
        scanJob = null
        _studioState.update {
            it.copy(
                scanPhotoUris = emptyList(),
                scanRotationDeg = 0,
                isScanningProcessing = false,
                scanProgress = 0f,
                scanProgressText = "",
                lastScanResult = null
            )
        }
    }

    fun setScanFilter(filter: ScanFilter) {
        _studioState.update { it.copy(scanFilter = filter, lastScanResult = null) }
    }

    fun rotateScan90() {
        _studioState.update {
            it.copy(scanRotationDeg = (it.scanRotationDeg + 90) % 360, lastScanResult = null)
        }
    }

    fun setScanExportPdf(exportPdf: Boolean) {
        _studioState.update { it.copy(scanExportPdf = exportPdf, lastScanResult = null) }
    }

    suspend fun renderScanPreview(uri: Uri, filter: ScanFilter, rotationDeg: Int): Bitmap? {
        return repository.renderScanPreview(uri, filter, rotationDeg)
    }

    fun saveScannedPhotos() {
        val s = _studioState.value
        if (s.scanPhotoUris.isEmpty() || s.isScanningProcessing) return
        scanJob = viewModelScope.launch {
            _studioState.update {
                it.copy(
                    isScanningProcessing = true,
                    scanProgress = 0f,
                    scanProgressText = "0/${s.scanPhotoUris.size} halaman…",
                    lastScanResult = null
                )
            }
            try {
                repository.saveScannedPhotos(
                    sourceUris = s.scanPhotoUris,
                    filter = s.scanFilter,
                    rotationDeg = s.scanRotationDeg,
                    exportPdf = s.scanExportPdf,
                    onProgress = { done, total ->
                        _studioState.update { cur ->
                            if (cur.isScanningProcessing) {
                                cur.copy(
                                    scanProgress = if (total > 0) done.toFloat() / total.toFloat() else 0f,
                                    scanProgressText = "$done/$total halaman selesai"
                                )
                            } else cur
                        }
                    }
                ).onSuccess { res ->
                    _studioState.update {
                        it.copy(isScanningProcessing = false, scanProgress = 1f, scanProgressText = "", lastScanResult = res)
                    }
                    val pdfNote = if (res.pdfResult != null) " + PDF" else ""
                    emitMessage("${res.pages.size} halaman scan$pdfNote berhasil disimpan!")
                }.onFailure { err ->
                    _studioState.update { it.copy(isScanningProcessing = false, scanProgress = 0f, scanProgressText = "") }
                    emitMessage(err.localizedMessage ?: "Gagal menyimpan hasil scan.")
                }
            } catch (_: CancellationException) {
                _studioState.update { it.copy(isScanningProcessing = false, scanProgress = 0f, scanProgressText = "") }
            }
        }
    }

    fun onMlKitScanSuccess(pageUris: List<Uri>, pdfUri: Uri?) {
        if (pageUris.isEmpty() && pdfUri == null) return
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            _studioState.update {
                it.copy(isScanningProcessing = true, scanProgress = 0.5f, scanProgressText = "Menyimpan hasil scan…")
            }
            try {
                repository.persistMlKitScan(pageUris, pdfUri)
                    .onSuccess { res ->
                        _studioState.update {
                            it.copy(isScanningProcessing = false, scanProgress = 1f, scanProgressText = "", lastScanResult = res)
                        }
                        val pdfNote = if (res.pdfResult != null) " + PDF" else ""
                        emitMessage("${res.pages.size} halaman scan$pdfNote berhasil disimpan!")
                    }
                    .onFailure { err ->
                        _studioState.update { it.copy(isScanningProcessing = false, scanProgress = 0f, scanProgressText = "") }
                        emitMessage(err.localizedMessage ?: "Gagal menyimpan hasil scan.")
                    }
            } catch (_: CancellationException) {
                _studioState.update { it.copy(isScanningProcessing = false, scanProgress = 0f, scanProgressText = "") }
            }
        }
    }

    fun openScanPdf(pdf: ScanPdfResult) {
        val opened = mediaStoreHelper.openMediaExternally(pdf.savedUri, "application/pdf", "Buka PDF")
        if (!opened) {
            emitMessage("Tidak ditemukan aplikasi pembaca PDF di perangkat.")
        }
    }

    fun shareScanPdf(pdf: ScanPdfResult) {
        runCatching {
            mediaStoreHelper.shareMedia(pdf.savedUri, "application/pdf", "Bagikan PDF")
        }.onFailure {
            emitMessage("Tidak dapat membuka menu bagikan PDF.")
        }
    }

    fun notifyMessage(message: String) {
        emitMessage(message)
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
