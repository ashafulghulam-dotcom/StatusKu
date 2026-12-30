package com.example

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesomeMosaic
import androidx.compose.material.icons.outlined.DownloadForOffline
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.AutoAwesomeMosaic
import androidx.compose.material.icons.rounded.DownloadForOffline
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.Coil
import coil.ImageLoader
import coil.decode.VideoFrameDecoder
import com.example.data.model.MainTab
import com.example.data.model.WhatsAppVariant
import com.example.di.AppContainer
import com.example.ui.screens.MediaViewerScreen
import com.example.ui.screens.SavedScreen
import com.example.ui.screens.SettingsSheet
import com.example.ui.screens.SocialScreen
import com.example.ui.screens.StatusScreen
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
    val viewerPayload by viewModel.viewerPayload.collectAsStateWithLifecycle()
    val showSettings by viewModel.showSettings.collectAsStateWithLifecycle()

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

    LaunchedEffect(Unit) {
        viewModel.messages.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge.copy(
                                        fontWeight = FontWeight.Bold
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Surface(
                                    shape = RoundedCornerShape(99.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Shield,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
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
                                modifier = Modifier.testTag("open_settings_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.cd_settings),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background
                        )
                    )
                },
                bottomBar = {
                    if (!useRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                            tonalElevation = 2.dp
                        ) {
                            Destinations.forEach { dest ->
                                val selected = currentTab == dest.tab
                                NavigationBarItem(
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
                                            style = MaterialTheme.typography.labelMedium
                                        )
                                    },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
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
                    if (useRail) {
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
                                    label = { Text(stringResource(dest.labelRes)) },
                                    modifier = Modifier.testTag(dest.testTag)
                                )
                            }
                            Spacer(modifier = Modifier.weight(1f))
                        }
                        Spacer(modifier = Modifier.width(1.dp))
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
                            MainTab.SAVED -> {
                                SavedScreen(
                                    state = savedState,
                                    onFilterChange = viewModel::setSavedFilter,
                                    onItemClick = viewModel::openSavedViewer,
                                    onItemLongClick = { entity ->
                                        viewModel.toggleSavedSelection(entity.id)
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
            visible = viewerPayload != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            viewerPayload?.let { payload ->
                MediaViewerScreen(
                    payload = payload,
                    onClose = viewModel::closeViewer,
                    onSave = viewModel::saveViewerItem,
                    onShare = viewModel::shareViewerItem,
                    onRepostWa = viewModel::repostViewerItem,
                    onDelete = viewModel::deleteViewerItem
                )
            }
        }

        if (showSettings) {
            SettingsSheet(
                settings = settings,
                hasWaPermission = viewModel.mediaStoreHelper.hasPersistedReadPermission(settings.waTreeUri),
                hasWaBusinessPermission = viewModel.mediaStoreHelper.hasPersistedReadPermission(settings.waBusinessTreeUri),
                onDismiss = { viewModel.setShowSettings(false) },
                onThemeChange = viewModel::setThemeMode,
                onReconnectFolder = { variant ->
                    viewModel.setShowSettings(false)
                    launchFolderPicker(variant)
                },
                onDisconnectFolder = viewModel::disconnectFolder,
                onClearHistory = {
                    viewModel.clearAllHistory()
                }
            )
        }
    }
}
