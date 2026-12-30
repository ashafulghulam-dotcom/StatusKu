package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Repeat
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.PauseCircle
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.media.MediaStoreHelper
import com.example.data.model.MediaDetailInfo
import com.example.data.model.MediaType
import com.example.data.model.ViewerPayload
import com.example.data.model.ViewerSession
import com.example.ui.components.adaptiveFocusHighlight
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@Composable
fun MediaViewerScreen(
    session: ViewerSession,
    onIndexChange: (Int) -> Unit,
    onLoadDetail: suspend (ViewerPayload) -> MediaDetailInfo,
    onClose: () -> Unit,
    onSave: () -> Unit,
    onShare: () -> Unit,
    onRepostWa: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenInTools: () -> Unit,
    onDelete: (deleteFromGallery: Boolean) -> Unit
) {
    BackHandler(onBack = onClose)

    val items = session.items
    if (items.isEmpty()) return

    val pagerState = rememberPagerState(
        initialPage = session.currentIndex.coerceIn(0, items.lastIndex),
        pageCount = { items.size }
    )
    val scope = rememberCoroutineScope()

    var controlsVisible by remember { mutableStateOf(true) }
    var isCurrentPhotoZoomed by remember { mutableStateOf(false) }
    var slideshowActive by remember { mutableStateOf(false) }
    var showDeleteDialog by remember { mutableStateOf(false) }
    var showDetailSheet by remember { mutableStateOf(false) }
    var detailInfo by remember { mutableStateOf<MediaDetailInfo?>(null) }
    var isLoadingDetail by remember { mutableStateOf(false) }

    var seekRequest by remember { mutableStateOf<Pair<Long, Int>?>(null) }
    var seekSeq by remember { mutableIntStateOf(0) }
    var togglePlaySeq by remember { mutableIntStateOf(0) }
    var toggleMuteSeq by remember { mutableIntStateOf(0) }

    // Keep ViewModel synced with HorizontalPager page
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { page ->
            isCurrentPhotoZoomed = false
            onIndexChange(page)
        }
    }

    // Clamp page safely when items are deleted
    LaunchedEffect(items.size) {
        if (pagerState.currentPage >= items.size) {
            pagerState.scrollToPage((items.size - 1).coerceAtLeast(0))
        }
    }

    val activePayload = items.getOrNull(pagerState.currentPage) ?: items.first()

    // Slideshow auto-advance on photos (videos advance when finished via ExoVideoPlayerBox)
    LaunchedEffect(slideshowActive, pagerState.currentPage, activePayload.mediaType, items.size) {
        if (slideshowActive && items.size > 1 && activePayload.mediaType == MediaType.PHOTO) {
            delay(4000L)
            val nextPage = (pagerState.currentPage + 1) % items.size
            pagerState.animateScrollToPage(nextPage)
        }
    }

    // Load EXIF / metadata when Info Sheet opens
    LaunchedEffect(showDetailSheet, activePayload.uri) {
        if (showDetailSheet) {
            isLoadingDetail = true
            detailInfo = onLoadDetail(activePayload)
            isLoadingDetail = false
        }
    }

    val focusRequester = remember { FocusRequester() }
    LaunchedEffect(Unit) {
        runCatching { focusRequester.requestFocus() }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .focusRequester(focusRequester)
            .focusable()
            .onPreviewKeyEvent { event ->
                if (event.type != KeyEventType.KeyDown) return@onPreviewKeyEvent false
                when (event.key) {
                    Key.Spacebar, Key.Enter, Key.NumPadEnter, Key.DirectionCenter, Key.MediaPlayPause -> {
                        if (activePayload.mediaType != MediaType.PHOTO) {
                            togglePlaySeq++
                            true
                        } else {
                            controlsVisible = !controlsVisible
                            true
                        }
                    }
                    Key.M -> {
                        if (activePayload.mediaType != MediaType.PHOTO) {
                            toggleMuteSeq++
                            true
                        } else false
                    }
                    Key.DirectionRight -> {
                        if (activePayload.mediaType != MediaType.PHOTO && !isCurrentPhotoZoomed) {
                            seekSeq++
                            seekRequest = 5000L to seekSeq
                            true
                        } else if (pagerState.currentPage < items.lastIndex) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            true
                        } else false
                    }
                    Key.DirectionLeft -> {
                        if (activePayload.mediaType != MediaType.PHOTO && !isCurrentPhotoZoomed) {
                            seekSeq++
                            seekRequest = -5000L to seekSeq
                            true
                        } else if (pagerState.currentPage > 0) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            true
                        } else false
                    }
                    Key.PageDown, Key.MediaNext -> {
                        if (pagerState.currentPage < items.lastIndex) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                            true
                        } else false
                    }
                    Key.PageUp, Key.MediaPrevious -> {
                        if (pagerState.currentPage > 0) {
                            scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                            true
                        } else false
                    }
                    Key.I -> {
                        showDetailSheet = true
                        true
                    }
                    else -> false
                }
            }
            .testTag("media_viewer_screen")
    ) {
        HorizontalPager(
            state = pagerState,
            userScrollEnabled = !isCurrentPhotoZoomed,
            key = { index -> "${items[index].uri}_${items[index].savedRecordId ?: index}" },
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val pageItem = items[page]
            val isCurrentPage = page == pagerState.currentPage
            if (pageItem.mediaType == MediaType.PHOTO) {
                ZoomablePhoto(
                    uri = pageItem.uri,
                    contentDescription = pageItem.fileName,
                    onZoomChanged = { zoomed ->
                        if (isCurrentPage) isCurrentPhotoZoomed = zoomed
                    },
                    onSingleTap = { controlsVisible = !controlsVisible }
                )
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    ExoVideoPlayerBox(
                        uri = pageItem.uri,
                        isCurrentPage = isCurrentPage,
                        controlsVisible = controlsVisible,
                        slideshowActive = slideshowActive,
                        seekRequestDeltaMs = if (isCurrentPage) seekRequest else null,
                        togglePlayRequestId = if (isCurrentPage) togglePlaySeq else 0,
                        toggleMuteRequestId = if (isCurrentPage) toggleMuteSeq else 0,
                        onSingleTap = { controlsVisible = !controlsVisible },
                        onVideoEnded = {
                            if (slideshowActive && items.size > 1) {
                                scope.launch {
                                    pagerState.animateScrollToPage((pagerState.currentPage + 1) % items.size)
                                }
                            }
                        }
                    )
                    if (pageItem.mediaType == MediaType.AUDIO) {
                        Column(
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(horizontal = 32.dp)
                                .padding(bottom = 84.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color(0xFF0F3D34),
                                modifier = Modifier.size(124.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Audiotrack,
                                        contentDescription = "Pemutar audio",
                                        tint = Color(0xFF34D399),
                                        modifier = Modifier.size(64.dp)
                                    )
                                }
                            }
                            Text(
                                text = pageItem.fileName,
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Audio M4A • ${MediaStoreHelper.formatFileSize(pageItem.sizeBytes)}",
                                style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                }
            }
        }

        // Hover / Remote friendly Left-Right navigation chevrons when multiple items exist
        AnimatedVisibility(
            visible = controlsVisible && items.size > 1,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterStart)
        ) {
            if (pagerState.currentPage > 0) {
                IconButton(
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage - 1) }
                    },
                    modifier = Modifier
                        .padding(start = 10.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000))
                        .testTag("viewer_prev_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Media sebelumnya",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = controlsVisible && items.size > 1,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.CenterEnd)
        ) {
            if (pagerState.currentPage < items.lastIndex) {
                IconButton(
                    onClick = {
                        scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                    },
                    modifier = Modifier
                        .padding(end = 10.dp)
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(Color(0x66000000))
                        .testTag("viewer_next_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Media berikutnya",
                        tint = Color.White,
                        modifier = Modifier.size(30.dp)
                    )
                }
            }
        }

        // Top translucent bar
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xCC000000), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onClose,
                    modifier = Modifier.testTag("viewer_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                        contentDescription = stringResource(R.string.cd_back),
                        tint = Color.White
                    )
                }
                Spacer(modifier = Modifier.width(6.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = activePayload.sourceLabel,
                            style = MaterialTheme.typography.titleMedium,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        if (items.size > 1) {
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = Color.White.copy(alpha = 0.2f)
                            ) {
                                Text(
                                    text = "${pagerState.currentPage + 1}/${items.size}",
                                    style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Text(
                        text = buildString {
                            append(MediaStoreHelper.formatFileSize(activePayload.sizeBytes))
                            val rel = MediaStoreHelper.formatRelativeTime(activePayload.timestamp)
                            if (rel.isNotEmpty()) {
                                append(" • ")
                                append(rel)
                            }
                        },
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = Color.White.copy(alpha = 0.78f)
                    )
                }

                if (items.size > 1) {
                    IconButton(
                        onClick = { slideshowActive = !slideshowActive },
                        modifier = Modifier.testTag("viewer_slideshow_button")
                    ) {
                        Icon(
                            imageVector = if (slideshowActive) Icons.Rounded.PauseCircle else Icons.Outlined.Slideshow,
                            contentDescription = if (slideshowActive) "Hentikan slideshow" else "Mulai slideshow",
                            tint = if (slideshowActive) Color(0xFF34D399) else Color.White
                        )
                    }
                }

                IconButton(
                    onClick = { showDetailSheet = true },
                    modifier = Modifier.testTag("viewer_info_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Info,
                        contentDescription = "Info detail media",
                        tint = Color.White
                    )
                }

                if (activePayload.savedRecordId != null) {
                    IconButton(
                        onClick = onToggleFavorite,
                        modifier = Modifier.testTag("viewer_favorite_button")
                    ) {
                        Icon(
                            imageVector = if (activePayload.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                            contentDescription = if (activePayload.isFavorite) "Hapus dari favorit" else "Tambah ke favorit",
                            tint = if (activePayload.isFavorite) Color(0xFFFBBF24) else Color.White
                        )
                    }
                }
            }
        }

        // Bottom translucent action bar
        AnimatedVisibility(
            visible = controlsVisible,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Surface(
                color = Color(0xCC0A1412),
                shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 680.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ViewerActionButton(
                        icon = if (activePayload.isAlreadySaved) Icons.Outlined.CheckCircle else Icons.Outlined.Download,
                        label = if (activePayload.isAlreadySaved) "Tersimpan" else "Simpan",
                        highlighted = !activePayload.isAlreadySaved,
                        onClick = onSave,
                        testTag = "viewer_save_button",
                        modifier = Modifier.weight(1f)
                    )
                    if (activePayload.mediaType != MediaType.AUDIO) {
                        ViewerActionButton(
                            icon = Icons.Outlined.Tune,
                            label = "Alat",
                            onClick = onOpenInTools,
                            testTag = "viewer_tools_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                    ViewerActionButton(
                        icon = Icons.Outlined.Repeat,
                        label = "Repost",
                        onClick = onRepostWa,
                        testTag = "viewer_repost_button",
                        modifier = Modifier.weight(1f)
                    )
                    ViewerActionButton(
                        icon = Icons.Outlined.Share,
                        label = "Bagikan",
                        onClick = onShare,
                        testTag = "viewer_share_button",
                        modifier = Modifier.weight(1f)
                    )
                    if (activePayload.savedRecordId != null) {
                        ViewerActionButton(
                            icon = Icons.Outlined.DeleteOutline,
                            label = "Hapus",
                            tint = Color(0xFFFCA5A5),
                            onClick = { showDeleteDialog = true },
                            testTag = "viewer_delete_button",
                            modifier = Modifier.weight(1f)
                        )
                    }
                }
            }
        }
    }

    if (showDetailSheet) {
        MediaDetailInfoSheet(
            detail = detailInfo,
            isLoading = isLoadingDetail,
            onDismiss = { showDetailSheet = false }
        )
    }

    if (showDeleteDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteDialog = false },
            title = { Text("Hapus Media Ini?") },
            text = {
                Text("Pilih apakah file juga akan dihapus dari Galeri perangkat atau hanya dari daftar StatusKu.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteDialog = false
                        onDelete(true)
                    },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    )
                ) {
                    Text("Hapus File", fontWeight = FontWeight.SemiBold)
                }
            },
            dismissButton = {
                Row(horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                    TextButton(onClick = { showDeleteDialog = false }) {
                        Text("Batal")
                    }
                    TextButton(onClick = {
                        showDeleteDialog = false
                        onDelete(false)
                    }) {
                        Text("Daftar Saja")
                    }
                }
            }
        )
    }
}

@Composable
private fun ViewerActionButton(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    highlighted: Boolean = false,
    tint: Color = Color.White,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val activeTint = if (highlighted) Color(0xFF34D399) else tint
    val actionShape = RoundedCornerShape(14.dp)
    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        modifier = modifier
            .adaptiveFocusHighlight(shape = actionShape, scaleOnFocus = 1.06f, borderWidth = 2.dp)
            .clip(actionShape)
            .clickable(onClick = onClick)
            .padding(horizontal = 4.dp, vertical = 8.dp)
            .testTag(testTag)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = activeTint,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = activeTint,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
