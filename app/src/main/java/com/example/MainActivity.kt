package com.example

import android.app.Activity
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import com.google.mlkit.vision.documentscanner.GmsDocumentScannerOptions
import com.google.mlkit.vision.documentscanner.GmsDocumentScanning
import com.google.mlkit.vision.documentscanner.GmsDocumentScanningResult
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import com.example.data.model.MainTab
import com.example.data.model.WhatsAppVariant
import com.example.di.AppContainer
import com.example.ui.components.adaptiveFocusHighlight
import com.example.ui.components.computeAdaptiveSpec
import com.example.ui.components.rememberIsTelevision
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.screens.SavedScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.SocialScreen
import com.example.ui.screens.StatusScreen
import com.example.ui.screens.StudioScreen
import com.example.ui.screens.ToolsScreen
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientStart
import com.example.ui.theme.StatusKuTheme
import com.example.ui.viewmodel.MainViewModel

class MainActivity : ComponentActivity() {

    private val appContainer by lazy { AppContainer(applicationContext) }
    private val viewModel: MainViewModel by viewModels {
        MainViewModel.Factory(appContainer.repository)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Configure Coil globally with VideoFrameDecoder for crisp video status thumbnails
        val imageLoader = ImageLoader.Builder(applicationContext)
            .components {
                add(VideoFrameDecoder.Factory())
            }
            .crossfade(true)
            .build()
        Coil.setImageLoader(imageLoader)

        handleIncomingIntent(intent)

        setContent {
            val settings by viewModel.settings.collectAsStateWithLifecycle()
            StatusKuTheme(themeMode = settings.themeMode) {
                StatusKuApp(viewModel = viewModel)
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleIncomingIntent(intent)
    }

    private fun handleIncomingIntent(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val mime = intent.type.orEmpty()
        when {
            mime == "text/plain" -> {
                intent.getStringExtra(Intent.EXTRA_TEXT)?.let { sharedText ->
                    viewModel.handleIncomingSharedText(sharedText)
                }
            }
            mime.startsWith("image/") || mime.startsWith("video/") -> {
                val streamUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    intent.getParcelableExtra(Intent.EXTRA_STREAM, Uri::class.java)
                } else {
                    @Suppress("DEPRECATION")
                    intent.getParcelableExtra<Uri>(Intent.EXTRA_STREAM)
                }
                streamUri?.let { uri ->
                    viewModel.importMediaUri(uri, switchToSaved = true)
                }
            }
        }
    }
}

private data class NavDestination(
    val tab: MainTab,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val Destinations = listOf(
    NavDestination(
        tab = MainTab.STATUS,
        labelRes = R.string.tab_status,
        selectedIcon = Icons.Rounded.AutoAwesomeMosaic,
        unselectedIcon = Icons.Outlined.AutoAwesomeMosaic,
        testTag = "nav_tab_status"
    ),
    NavDestination(
        tab = MainTab.SOCIAL,
        labelRes = R.string.tab_social,
        selectedIcon = Icons.Rounded.DownloadForOffline,
        unselectedIcon = Icons.Outlined.DownloadForOffline,
        testTag = "nav_tab_social"
    ),
    NavDestination(
        tab = MainTab.TOOLS,
        labelRes = R.string.tab_tools,
        selectedIcon = Icons.Rounded.Tune,
        unselectedIcon = Icons.Outlined.Tune,
        testTag = "nav_tab_tools"
    ),
    NavDestination(
        tab = MainTab.STUDIO,
        labelRes = R.string.tab_studio,
        selectedIcon = Icons.Rounded.AutoAwesome,
        unselectedIcon = Icons.Outlined.AutoAwesome,
        testTag = "nav_tab_studio"
    ),
    NavDestination(
        tab = MainTab.SAVED,
        labelRes = R.string.tab_saved,
        selectedIcon = Icons.Rounded.Folder,
        unselectedIcon = Icons.Outlined.Folder,
        testTag = "nav_tab_saved"
    )
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun StatusKuApp(viewModel: MainViewModel) {
    val currentTab by viewModel.currentTab.collectAsStateWithLifecycle()
    val statusState by viewModel.statusState.collectAsStateWithLifecycle()
    val savedState by viewModel.savedState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val urlInput by viewModel.urlInput.collectAsStateWithLifecycle()
    val socialResult by viewModel.socialResult.collectAsStateWithLifecycle()
    val downloadTask by viewModel.downloadTask.collectAsStateWithLifecycle()
    val linkHistory by viewModel.linkHistory.collectAsStateWithLifecycle()
    val viewerSession by viewModel.viewerSession.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()
    val toolsState by viewModel.toolsState.collectAsStateWithLifecycle()
    val studioState by viewModel.studioState.collectAsStateWithLifecycle()
    val cacheSizeBytes by viewModel.cacheSizeBytes.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var pendingVariantForFolder by remember { mutableStateOf(WhatsAppVariant.STANDARD) }

    val folderPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            viewModel.onFolderGranted(pendingVariantForFolder, uri)
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.importMediaUri(uri, switchToSaved = true)
        }
    }

    val toolsPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onToolMediaPicked(uri)
        }
    }

    val toolsBatchPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onBatchPhotosPicked(uris)
        }
    }

    val launchFolderPicker: (WhatsAppVariant) -> Unit = { variant ->
        pendingVariantForFolder = variant
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val initialUri = viewModel.mediaStoreHelper.buildWhatsAppInitialUri(variant)
            folderPickerLauncher.launch(initialUri)
        } else {
            folderPickerLauncher.launch(null)
        }
    }

    val launchPhotoPicker: () -> Unit = {
        photoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    val launchToolsPhotoPicker: () -> Unit = {
        toolsPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchToolsBatchPhotoPicker: () -> Unit = {
        toolsBatchPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchToolsVideoPicker: () -> Unit = {
        toolsPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    val launchToolsAnyPicker: () -> Unit = {
        toolsPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
        )
    }

    val studioWatermarkPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 20)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onWatermarkPhotosPicked(uris)
        }
    }

    val studioAudioPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onAudioVideoPicked(uri)
        }
    }

    val launchStudioWatermarkPicker: () -> Unit = {
        studioWatermarkPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchStudioAudioPicker: () -> Unit = {
        studioAudioPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
        )
    }

    val stickerPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onStickerPhotoPicked(uri)
        }
    }

    val bgPhotoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            viewModel.onBgPhotoPicked(uri)
        }
    }

    val scanPhotosPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(maxItems = 10)
    ) { uris ->
        if (uris.isNotEmpty()) {
            viewModel.onScanPhotosPicked(uris)
        }
    }

    val context = LocalContext.current
    val mlKitScannerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val scanResult = GmsDocumentScanningResult.fromActivityResultIntent(result.data)
            val pageUris = scanResult?.pages?.map { it.imageUri }.orEmpty()
            val pdfUri = scanResult?.pdf?.uri
            viewModel.onMlKitScanSuccess(pageUris, pdfUri)
        }
    }

    val mlKitScannerClient = remember {
        val options = GmsDocumentScannerOptions.Builder()
            .setGalleryImportAllowed(true)
            .setPageLimit(15)
            .setResultFormats(
                GmsDocumentScannerOptions.RESULT_FORMAT_JPEG,
                GmsDocumentScannerOptions.RESULT_FORMAT_PDF
            )
            .setScannerMode(GmsDocumentScannerOptions.SCANNER_MODE_FULL)
            .build()
        GmsDocumentScanning.getClient(options)
    }

    val launchCameraDocScanner: () -> Unit = {
        val activity = context as? Activity
        if (activity != null) {
            mlKitScannerClient.getStartScanIntent(activity)
                .addOnSuccessListener { intentSender ->
                    val request = IntentSenderRequest.Builder(intentSender).build()
                    mlKitScannerLauncher.launch(request)
                }
                .addOnFailureListener {
                    viewModel.notifyMessage(
                        "Pemindai kamera ML Kit belum tersedia di perangkat ini. Gunakan Pilih Foto dari Galeri."
                    )
                }
        } else {
            viewModel.notifyMessage("Tidak dapat membuka pemindai kamera.")
        }
    }

    val launchStickerPhotoPicker: () -> Unit = {
        stickerPhotoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchBgPhotoPicker: () -> Unit = {
        bgPhotoPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    val launchScanPhotosPicker: () -> Unit = {
        scanPhotosPickerLauncher.launch(
            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
        )
    }

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val isTv = rememberIsTelevision()

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val adaptive = computeAdaptiveSpec(maxWidth, maxHeight, isTv)
            val useRail = adaptive.useNavRail
            val useSidebar = adaptive.usePermanentSidebar

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    if (!useSidebar) {
                        Column {
                            TopAppBar(
                                title = {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        StatusKuBrandMark(size = 34.dp)
                                        Text(
                                            text = stringResource(R.string.app_name),
                                            style = MaterialTheme.typography.titleLarge.copy(
                                                fontWeight = FontWeight.Bold
                                            ),
                                            color = MaterialTheme.colorScheme.onSurface
                                        )
                                        Surface(
                                            shape = RoundedCornerShape(99.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer,
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                            )
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Shield,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(12.dp)
                                                )
                                                Text(
                                                    text = "Bebas Iklan",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                                )
                                            }
                                        }
                                    }
                                },
                                actions = {
                                    IconButton(
                                        onClick = { viewModel.setShowSettings(true) },
                                        modifier = Modifier
                                            .padding(end = 4.dp)
                                            .testTag("open_settings_button")
                                    ) {
                                        Surface(
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                            modifier = Modifier.size(36.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.Outlined.Settings,
                                                    contentDescription = stringResource(R.string.cd_settings),
                                                    tint = MaterialTheme.colorScheme.onSurface,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                },
                                colors = TopAppBarDefaults.topAppBarColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                )
                            )
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                            )
                        }
                    }
                },
                bottomBar = {
                    if (!useRail && !useSidebar) {
                        Column {
                            HorizontalDivider(
                                thickness = 1.dp,
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                            )
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                                tonalElevation = 0.dp
                            ) {
                                Destinations.forEach { dest ->
                                    val selected = currentTab == dest.tab
                                    NavigationBarItem(
                                        selected = selected,
                                        onClick = { viewModel.selectTab(dest.tab) },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                                contentDescription = stringResource(dest.labelRes),
                                                modifier = Modifier.size(22.dp)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = stringResource(dest.labelRes),
                                                style = MaterialTheme.typography.labelSmall.copy(
                                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                                ),
                                                maxLines = 1,
                                                softWrap = false,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                            indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                            unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                        ),
                                        modifier = Modifier.testTag(dest.testTag)
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useSidebar) {
                        AdaptiveSidebar(
                            currentTab = currentTab,
                            isTv = adaptive.isTv,
                            onSelectTab = viewModel::selectTab,
                            onOpenSettings = { viewModel.setShowSettings(true) }
                        )
                        VerticalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                        )
                    } else if (useRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            Spacer(modifier = Modifier.weight(0.2f))
                            Destinations.forEach { dest ->
                                val selected = currentTab == dest.tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(dest.tab) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                            contentDescription = stringResource(dest.labelRes)
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = stringResource(dest.labelRes),
                                            style = MaterialTheme.typography.labelSmall.copy(
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            ),
                                            maxLines = 1
                                        )
                                    },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.onSurface,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                                    ),
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        VerticalDivider(
                            thickness = 1.dp,
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
                        )
                    }

                    Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        when (currentTab) {
                            MainTab.STATUS -> {
                                StatusScreen(
                                    state = statusState,
                                    onSelectVariant = viewModel::selectWhatsAppVariant,
                                    onRequestFolderAccess = launchFolderPicker,
                                    onImportFromGallery = launchPhotoPicker,
                                    onRefresh = viewModel::refreshStatuses,
                                    onFilterChange = viewModel::setStatusFilter,
                                    onSortChange = viewModel::setStatusSort,
                                    onSearchQueryChange = viewModel::setStatusSearchQuery,
                                    onSaveAllUnsaved = viewModel::saveAllUnsavedStatuses,
                                    onItemClick = viewModel::openStatusViewer,
                                    onItemLongClick = viewModel::toggleStatusSelection,
                                    onQuickSave = viewModel::saveStatusItem,
                                    onSelectAll = viewModel::selectAllStatuses,
                                    onClearSelection = viewModel::clearStatusSelection,
                                    onSaveSelected = viewModel::saveSelectedStatuses
                                )
                            }
                            MainTab.SOCIAL -> {
                                SocialScreen(
                                    urlInput = urlInput,
                                    result = socialResult,
                                    downloadTask = downloadTask,
                                    history = linkHistory,
                                    onUrlChange = viewModel::onUrlInputChanged,
                                    onAnalyzeClick = { viewModel.analyzeSocialUrl() },
                                    onDownloadMedia = viewModel::downloadAnalyzedMedia,
                                    onDownloadAll = viewModel::downloadAllMedia,
                                    onCancelDownload = viewModel::cancelActiveDownload,
                                    onOpenExternal = viewModel::openExternalUrl,
                                    onImportFromGallery = launchPhotoPicker,
                                    onHistoryClick = viewModel::useHistoryUrl,
                                    onDeleteHistory = viewModel::deleteHistoryItem,
                                    onClearHistory = viewModel::clearAllHistory
                                )
                            }
                            MainTab.TOOLS -> {
                                ToolsScreen(
                                    state = toolsState,
                                    onModeChange = viewModel::setToolMode,
                                    onPickPhoto = launchToolsPhotoPicker,
                                    onPickVideo = launchToolsVideoPicker,
                                    onPickAny = launchToolsAnyPicker,
                                    onPickBatchPhotos = launchToolsBatchPhotoPicker,
                                    onClearMedia = viewModel::clearToolMedia,
                                    onClearBatch = viewModel::clearBatchPhotos,
                                    onPhotoQualityChange = viewModel::setPhotoQuality,
                                    onPhotoResolutionChange = viewModel::setPhotoResolution,
                                    onPhotoFormatChange = viewModel::setPhotoFormat,
                                    onPhotoTargetSizeChange = viewModel::setPhotoTargetSize,
                                    onVideoQualityChange = viewModel::setVideoQualityPreset,
                                    onVideoTargetSizeChange = viewModel::setVideoTargetSize,
                                    onVideoFormatChange = viewModel::setVideoFormat,
                                    onCropRatioChange = viewModel::setPhotoCropRatio,
                                    onRotate90 = viewModel::rotatePhoto90,
                                    onToggleFlip = viewModel::toggleFlipPhoto,
                                    onResetTransform = viewModel::resetPhotoTransform,
                                    onStripExifChange = viewModel::setStripExif,
                                    onStartProcess = viewModel::runToolProcess,
                                    onCancelProcess = viewModel::cancelToolProcess,
                                    onStartBatch = viewModel::runBatchPhotoProcess,
                                    onCancelBatch = viewModel::cancelBatchProcess,
                                    onViewResult = viewModel::openToolResultViewer,
                                    onShareResult = viewModel::shareToolResult,
                                    onRepostResult = viewModel::repostToolResult,
                                    onViewProcessedItem = viewModel::openProcessedItemViewer,
                                    onRepostProcessedItem = viewModel::repostProcessedItem
                                )
                            }
                            MainTab.STUDIO -> {
                                StudioScreen(
                                    state = studioState,
                                    onSelectTool = viewModel::setStudioTool,
                                    onCountryCodeChange = viewModel::setDirectCountryCode,
                                    onPhoneChange = viewModel::setDirectPhoneNumber,
                                    onDirectMessageChange = viewModel::setDirectMessage,
                                    onDirectVariantChange = viewModel::setDirectVariant,
                                    onOpenDirectChat = viewModel::openDirectWhatsAppChat,
                                    onQrLinkChange = viewModel::setQrLinkInput,
                                    onQrLabelChange = viewModel::setQrLabelInput,
                                    onQrThemeChange = viewModel::setQrTheme,
                                    onQrIncludeCardFrameChange = viewModel::setQrIncludeCardFrame,
                                    onSaveQr = viewModel::saveQrCode,
                                    onPickStickerPhoto = launchStickerPhotoPicker,
                                    onClearStickerPhoto = viewModel::clearStickerPhoto,
                                    onStickerShapeChange = viewModel::setStickerShape,
                                    onStickerWhiteBorderChange = viewModel::setStickerWhiteBorder,
                                    onStickerBorderWidthChange = viewModel::setStickerBorderWidth,
                                    onStickerTopTextChange = viewModel::setStickerTopText,
                                    onStickerBottomTextChange = viewModel::setStickerBottomText,
                                    onRenderStickerPreview = viewModel::renderStickerPreview,
                                    onSaveSticker = viewModel::saveSticker,
                                    onPickBgPhoto = launchBgPhotoPicker,
                                    onClearBgPhoto = viewModel::clearBgPhoto,
                                    onBgEngineChange = viewModel::setBgEngine,
                                    onBgToleranceChange = viewModel::setBgTolerance,
                                    onBgFillPresetChange = viewModel::setBgFillPreset,
                                    onRetryBgProcess = viewModel::runBackgroundRemoval,
                                    onSaveBg = viewModel::saveBgRemovedImage,
                                    onSendBgToSticker = viewModel::sendBgResultToSticker,
                                    onLaunchCameraScan = launchCameraDocScanner,
                                    onPickScanPhotos = launchScanPhotosPicker,
                                    onClearScanPhotos = viewModel::clearScanPhotos,
                                    onScanFilterChange = viewModel::setScanFilter,
                                    onRotateScan90 = viewModel::rotateScan90,
                                    onScanExportPdfChange = viewModel::setScanExportPdf,
                                    onRenderScanPreview = viewModel::renderScanPreview,
                                    onSaveScannedPhotos = viewModel::saveScannedPhotos,
                                    onOpenScanPdf = viewModel::openScanPdf,
                                    onShareScanPdf = viewModel::shareScanPdf,
                                    onQuoteTextChange = viewModel::setQuoteText,
                                    onQuoteAuthorChange = viewModel::setQuoteAuthor,
                                    onQuoteThemeChange = viewModel::setQuoteTheme,
                                    onQuoteAlignChange = viewModel::setQuoteAlign,
                                    onQuoteFontSizeChange = viewModel::setQuoteFontSize,
                                    onSaveQuote = viewModel::saveQuoteCard,
                                    onPickWatermarkPhotos = launchStudioWatermarkPicker,
                                    onClearWatermarkPhotos = viewModel::clearWatermarkPhotos,
                                    onWatermarkTextChange = viewModel::updateWatermarkText,
                                    onWatermarkPositionChange = viewModel::updateWatermarkPosition,
                                    onWatermarkSizeChange = viewModel::updateWatermarkSize,
                                    onWatermarkOpacityChange = viewModel::updateWatermarkOpacity,
                                    onWatermarkLightTextChange = viewModel::updateWatermarkLightText,
                                    onWatermarkBackdropChange = viewModel::updateWatermarkBackdrop,
                                    onStartWatermark = viewModel::runBatchWatermark,
                                    onCancelWatermark = viewModel::cancelWatermark,
                                    onPickAudioVideo = launchStudioAudioPicker,
                                    onClearAudioVideo = viewModel::clearAudioVideo,
                                    onStartAudioExtract = viewModel::runAudioExtraction,
                                    onCancelAudioExtract = viewModel::cancelAudioExtraction,
                                    onPlayAudioInApp = viewModel::openAudioInViewer,
                                    onOpenAudioExternal = viewModel::openAudioResult,
                                    onShareAudio = viewModel::shareAudioResult,
                                    onViewResult = viewModel::openProcessedItemViewer,
                                    onShareResult = viewModel::shareProcessedItem,
                                    onRepostResult = viewModel::repostProcessedItem
                                )
                            }
                            MainTab.SAVED -> {
                                SavedScreen(
                                    state = savedState,
                                    onFilterChange = viewModel::setSavedFilter,
                                    onSortChange = viewModel::setSavedSort,
                                    onSearchQueryChange = viewModel::setSavedSearchQuery,
                                    onItemClick = viewModel::openSavedViewer,
                                    onItemLongClick = { entity ->
                                        viewModel.toggleSavedSelection(entity.id)
                                    },
                                    onToggleFavorite = viewModel::toggleSavedFavorite,
                                    onSendToTools = { entity ->
                                        viewModel.sendMediaToTools(Uri.parse(entity.savedUri))
                                    },
                                    onSelectAll = viewModel::selectAllSaved,
                                    onClearSelection = viewModel::clearSavedSelection,
                                    onDeleteSelected = viewModel::deleteSelectedSaved,
                                    onGoToStatusTab = { viewModel.selectTab(MainTab.STATUS) },
                                    onImportFromGallery = launchPhotoPicker
                                )
                            }
                        }
                    }
                }
            }
        }

        // Full-screen immersive Photo/Video Viewer overlay
        AnimatedVisibility(
            visible = viewerSession != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            viewerSession?.let { session ->
                MediaViewerScreen(
                    session = session,
                    onIndexChange = viewModel::updateViewerIndex,
                    onLoadDetail = viewModel::loadViewerDetail,
                    onClose = viewModel::closeViewer,
                    onSave = viewModel::saveViewerItem,
                    onShare = viewModel::shareViewerItem,
                    onRepostWa = viewModel::repostViewerItem,
                    onToggleFavorite = viewModel::toggleViewerFavorite,
                    onOpenInTools = {
                        session.activeItem?.let { item ->
                            viewModel.sendMediaToTools(item.uri)
                        }
                    },
                    onDelete = viewModel::deleteViewerItem
                )
            }
        }

        if (showSettings) {
            SettingsSheet(
                settings = settings,
                hasWaPermission = viewModel.mediaStoreHelper.hasPersistedReadPermission(settings.waTreeUri),
                hasWaBusinessPermission = viewModel.mediaStoreHelper.hasPersistedReadPermission(settings.waBusinessTreeUri),
                cacheSizeBytes = cacheSizeBytes,
                onDismiss = { viewModel.setShowSettings(false) },
                onThemeChange = viewModel::setThemeMode,
                onReconnectFolder = { variant ->
                    viewModel.setShowSettings(false)
                    launchFolderPicker(variant)
                },
                onDisconnectFolder = viewModel::disconnectFolder,
                onClearHistory = {
                    viewModel.clearAllHistory()
                },
                onClearCache = viewModel::clearAppCache,
                onCleanupMissing = viewModel::cleanupMissingSavedEntries
            )
        }
    }
}

@Composable
private fun StatusKuBrandMark(size: Dp) {
    Box(
        modifier = Modifier
            .size(size)
            .clip(RoundedCornerShape(size * 0.30f))
            .background(
                Brush.linearGradient(
                    colors = listOf(HeroGradientStart, HeroGradientEnd)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = Icons.Rounded.AutoAwesomeMosaic,
            contentDescription = null,
            tint = Color.White,
            modifier = Modifier.size(size * 0.56f)
        )
    }
}

@Composable
private fun AdaptiveSidebar(
    currentTab: MainTab,
    isTv: Boolean,
    onSelectTab: (MainTab) -> Unit,
    onOpenSettings: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        tonalElevation = 0.dp,
        modifier = Modifier
            .width(if (isTv) 252.dp else 232.dp)
            .fillMaxHeight()
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = if (isTv) 24.dp else 20.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                StatusKuBrandMark(size = 40.dp)
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (isTv) "TV • Bebas Iklan" else "Bebas Iklan",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            HorizontalDivider(
                modifier = Modifier.padding(vertical = 10.dp),
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            )

            Destinations.forEach { dest ->
                val selected = currentTab == dest.tab
                val itemShape = RoundedCornerShape(14.dp)
                Surface(
                    shape = itemShape,
                    color = if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    border = if (selected) BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)) else null,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .adaptiveFocusHighlight(shape = itemShape, scaleOnFocus = 1.03f, borderWidth = 2.dp)
                        .clip(itemShape)
                        .clickable { onSelectTab(dest.tab) }
                        .testTag(dest.testTag)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(horizontal = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                            contentDescription = null,
                            tint = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(21.dp)
                        )
                        Text(
                            text = stringResource(dest.labelRes),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                            ),
                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.weight(1f))

            val settingsShape = RoundedCornerShape(14.dp)
            Surface(
                shape = settingsShape,
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .adaptiveFocusHighlight(shape = settingsShape, scaleOnFocus = 1.03f, borderWidth = 2.dp)
                    .clip(settingsShape)
                    .clickable(onClick = onOpenSettings)
                    .testTag("open_settings_button")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Settings,
                        contentDescription = stringResource(R.string.cd_settings),
                        tint = MaterialTheme.colorScheme.onSurface,
                        modifier = Modifier.size(20.dp)
                    )
                    Text(
                        text = stringResource(R.string.settings_title),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
        }
    }
}
