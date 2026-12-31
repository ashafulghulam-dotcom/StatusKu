package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.Compress
import androidx.compose.material.icons.outlined.ContentCut
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Transform
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Compress
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.Transform
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.media.MediaStoreHelper
import com.example.data.model.MediaType
import com.example.data.model.PhotoCropRatio
import com.example.data.model.PhotoFormat
import com.example.data.model.PhotoResolutionPreset
import com.example.data.model.PhotoTargetSize
import com.example.data.model.SelectedToolMedia
import com.example.data.model.ToolMode
import com.example.data.model.ToolProcessedResult
import com.example.data.model.VideoFormat
import com.example.data.model.VideoQualityPreset
import com.example.data.model.VideoTargetSize
import com.example.ui.components.adaptiveFocusHighlight
import com.example.ui.components.computeAdaptiveSpec
import com.example.ui.components.rememberIsTelevision
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.HeroBadgeHighlight
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.ToolsUiState
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ToolsScreen(
    state: ToolsUiState,
    onModeChange: (ToolMode) -> Unit,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickAny: () -> Unit,
    onPickBatchPhotos: () -> Unit,
    onClearMedia: () -> Unit,
    onClearBatch: () -> Unit,
    onPhotoQualityChange: (Int) -> Unit,
    onPhotoResolutionChange: (PhotoResolutionPreset) -> Unit,
    onPhotoFormatChange: (PhotoFormat) -> Unit,
    onPhotoTargetSizeChange: (PhotoTargetSize) -> Unit,
    onVideoQualityChange: (VideoQualityPreset) -> Unit,
    onVideoTargetSizeChange: (VideoTargetSize) -> Unit,
    onVideoFormatChange: (VideoFormat) -> Unit,
    onCropRatioChange: (PhotoCropRatio) -> Unit,
    onRotate90: () -> Unit,
    onToggleFlip: () -> Unit,
    onResetTransform: () -> Unit,
    onStripExifChange: (Boolean) -> Unit,
    onStartProcess: () -> Unit,
    onCancelProcess: () -> Unit,
    onStartBatch: () -> Unit,
    onCancelBatch: () -> Unit,
    onViewResult: () -> Unit,
    onShareResult: () -> Unit,
    onRepostResult: () -> Unit,
    onViewProcessedItem: (ToolProcessedResult) -> Unit,
    onRepostProcessedItem: (ToolProcessedResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = rememberIsTelevision()

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptive = computeAdaptiveSpec(maxWidth, maxHeight, isTv)

        if (adaptive.useTwoPaneSocial) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = adaptive.horizontalPadding, vertical = adaptive.verticalPadding),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                Column(
                    modifier = Modifier
                        .weight(0.46f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ToolsHeaderCard(mode = state.mode)
                    ModeSwitcher(mode = state.mode, onModeChange = onModeChange)
                    if (state.batchUris.isEmpty()) {
                        MediaSelectionSection(
                            media = state.selectedMedia,
                            showBatchEntry = state.mode != ToolMode.EDIT_SPLIT,
                            onPickPhoto = onPickPhoto,
                            onPickVideo = onPickVideo,
                            onPickBatchPhotos = onPickBatchPhotos,
                            onChangeMedia = onPickAny,
                            onClearMedia = onClearMedia
                        )
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                }

                Column(
                    modifier = Modifier
                        .weight(0.54f)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    if (state.batchUris.isNotEmpty()) {
                        BatchPhotoWorkspace(
                            uris = state.batchUris,
                            mode = state.mode,
                            photoFormat = state.photoFormat,
                            photoQuality = state.photoQuality,
                            photoResolution = state.photoResolution,
                            photoTargetSize = state.photoTargetSize,
                            stripExif = state.stripExif,
                            isProcessing = state.isBatchProcessing,
                            progress = state.batchProgress,
                            progressText = state.batchProgressText,
                            result = state.batchResult,
                            onPickMore = onPickBatchPhotos,
                            onClearBatch = onClearBatch,
                            onFormatChange = onPhotoFormatChange,
                            onQualityChange = onPhotoQualityChange,
                            onResolutionChange = onPhotoResolutionChange,
                            onTargetSizeChange = onPhotoTargetSizeChange,
                            onStripExifChange = onStripExifChange,
                            onStartBatch = onStartBatch,
                            onCancelBatch = onCancelBatch,
                            onViewItem = onViewProcessedItem
                        )
                    } else {
                        ToolsOptionsAndActions(
                            state = state,
                            onPhotoQualityChange = onPhotoQualityChange,
                            onPhotoResolutionChange = onPhotoResolutionChange,
                            onPhotoFormatChange = onPhotoFormatChange,
                            onPhotoTargetSizeChange = onPhotoTargetSizeChange,
                            onVideoQualityChange = onVideoQualityChange,
                            onVideoTargetSizeChange = onVideoTargetSizeChange,
                            onVideoFormatChange = onVideoFormatChange,
                            onCropRatioChange = onCropRatioChange,
                            onRotate90 = onRotate90,
                            onToggleFlip = onToggleFlip,
                            onResetTransform = onResetTransform,
                            onStripExifChange = onStripExifChange,
                            onStartProcess = onStartProcess,
                            onCancelProcess = onCancelProcess,
                            onViewResult = onViewResult,
                            onShareResult = onShareResult,
                            onRepostResult = onRepostResult,
                            onViewProcessedItem = onViewProcessedItem,
                            onRepostProcessedItem = onRepostProcessedItem
                        )
                    }
                    Spacer(modifier = Modifier.height(24.dp))
                }
            }
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .widthIn(max = 640.dp)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = adaptive.horizontalPadding, vertical = adaptive.verticalPadding),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    ToolsHeaderCard(mode = state.mode)
                    ModeSwitcher(mode = state.mode, onModeChange = onModeChange)
                    if (state.batchUris.isNotEmpty()) {
                        BatchPhotoWorkspace(
                            uris = state.batchUris,
                            mode = state.mode,
                            photoFormat = state.photoFormat,
                            photoQuality = state.photoQuality,
                            photoResolution = state.photoResolution,
                            photoTargetSize = state.photoTargetSize,
                            stripExif = state.stripExif,
                            isProcessing = state.isBatchProcessing,
                            progress = state.batchProgress,
                            progressText = state.batchProgressText,
                            result = state.batchResult,
                            onPickMore = onPickBatchPhotos,
                            onClearBatch = onClearBatch,
                            onFormatChange = onPhotoFormatChange,
                            onQualityChange = onPhotoQualityChange,
                            onResolutionChange = onPhotoResolutionChange,
                            onTargetSizeChange = onPhotoTargetSizeChange,
                            onStripExifChange = onStripExifChange,
                            onStartBatch = onStartBatch,
                            onCancelBatch = onCancelBatch,
                            onViewItem = onViewProcessedItem
                        )
                    } else {
                        MediaSelectionSection(
                            media = state.selectedMedia,
                            showBatchEntry = state.mode != ToolMode.EDIT_SPLIT,
                            onPickPhoto = onPickPhoto,
                            onPickVideo = onPickVideo,
                            onPickBatchPhotos = onPickBatchPhotos,
                            onChangeMedia = onPickAny,
                            onClearMedia = onClearMedia
                        )
                        ToolsOptionsAndActions(
                            state = state,
                            onPhotoQualityChange = onPhotoQualityChange,
                            onPhotoResolutionChange = onPhotoResolutionChange,
                            onPhotoFormatChange = onPhotoFormatChange,
                            onPhotoTargetSizeChange = onPhotoTargetSizeChange,
                            onVideoQualityChange = onVideoQualityChange,
                            onVideoTargetSizeChange = onVideoTargetSizeChange,
                            onVideoFormatChange = onVideoFormatChange,
                            onCropRatioChange = onCropRatioChange,
                            onRotate90 = onRotate90,
                            onToggleFlip = onToggleFlip,
                            onResetTransform = onResetTransform,
                            onStripExifChange = onStripExifChange,
                            onStartProcess = onStartProcess,
                            onCancelProcess = onCancelProcess,
                            onViewResult = onViewResult,
                            onShareResult = onShareResult,
                            onRepostResult = onRepostResult,
                            onViewProcessedItem = onViewProcessedItem,
                            onRepostProcessedItem = onRepostProcessedItem
                        )
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun ToolsHeaderCard(mode: ToolMode) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = HeroGradientStart
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .background(
                    Brush.linearGradient(
                        colors = listOf(HeroGradientStart, HeroGradientMid, HeroGradientEnd)
                    )
                )
                .padding(horizontal = 20.dp, vertical = 18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Surface(
                    shape = RoundedCornerShape(99.dp),
                    color = Color.White.copy(alpha = 0.16f)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shield,
                            contentDescription = null,
                            tint = HeroBadgeHighlight,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "100% Lokal • Tanpa Unggah",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = when (mode) {
                                ToolMode.COMPRESS -> Icons.Rounded.Compress
                                ToolMode.CONVERT -> Icons.Rounded.Transform
                                ToolMode.EDIT_SPLIT -> Icons.Rounded.ContentCut
                            },
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = when (mode) {
                                ToolMode.COMPRESS -> "Kompres Foto & Video"
                                ToolMode.CONVERT -> "Ubah Format Media"
                                ToolMode.EDIT_SPLIT -> "Edit Foto & Potong 30 dtk"
                            },
                            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold),
                            color = Color.White
                        )
                        Text(
                            text = when (mode) {
                                ToolMode.COMPRESS -> "Kecilkan ukuran file tanpa mengorbankan kejernihan."
                                ToolMode.CONVERT -> "Konversi JPG, PNG, WebP, MP4, MKV dengan cepat."
                                ToolMode.EDIT_SPLIT -> "Potong rasio, putar, atau bagi video status 30 detik."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.88f),
                            maxLines = 2
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ModeSwitcher(
    mode: ToolMode,
    onModeChange: (ToolMode) -> Unit
) {
    val options = listOf(ToolMode.COMPRESS, ToolMode.CONVERT, ToolMode.EDIT_SPLIT)
    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
        options.forEachIndexed { index, item ->
            val selected = mode == item
            SegmentedButton(
                selected = selected,
                onClick = { onModeChange(item) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = options.size),
                icon = {
                    Icon(
                        imageVector = when (item) {
                            ToolMode.COMPRESS -> if (selected) Icons.Rounded.Compress else Icons.Outlined.Compress
                            ToolMode.CONVERT -> if (selected) Icons.Rounded.Transform else Icons.Outlined.Transform
                            ToolMode.EDIT_SPLIT -> if (selected) Icons.Rounded.ContentCut else Icons.Outlined.ContentCut
                        },
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                },
                label = {
                    Text(
                        text = item.label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("tools_mode_${item.name.lowercase()}")
            )
        }
    }
}

@Composable
private fun MediaSelectionSection(
    media: SelectedToolMedia?,
    showBatchEntry: Boolean,
    onPickPhoto: () -> Unit,
    onPickVideo: () -> Unit,
    onPickBatchPhotos: () -> Unit,
    onChangeMedia: () -> Unit,
    onClearMedia: () -> Unit
) {
    if (media == null) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = "Pilih Media",
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                PickerCard(
                    title = "Pilih Foto",
                    subtitle = "JPG, PNG, WEBP",
                    icon = Icons.Rounded.Image,
                    onClick = onPickPhoto,
                    testTag = "tools_pick_photo",
                    modifier = Modifier.weight(1f)
                )
                PickerCard(
                    title = "Pilih Video",
                    subtitle = "MP4, MKV, 3GP",
                    icon = Icons.Rounded.Videocam,
                    onClick = onPickVideo,
                    testTag = "tools_pick_video",
                    modifier = Modifier.weight(1f)
                )
            }
            if (showBatchEntry) {
                BatchPhotoEntryCard(onPickBatchPhotos = onPickBatchPhotos)
            }
        }
    } else {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(76.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                    contentAlignment = Alignment.Center
                ) {
                    AsyncImage(
                        model = media.uri,
                        contentDescription = media.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (media.mediaType == MediaType.VIDEO) {
                        Surface(
                            shape = RoundedCornerShape(99.dp),
                            color = MaterialTheme.colorScheme.scrim.copy(alpha = 0.65f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.inverseOnSurface,
                                modifier = Modifier
                                    .padding(4.dp)
                                    .size(18.dp)
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = media.fileName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = media.currentExtension,
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                        Text(
                            text = MediaStoreHelper.formatFileSize(media.sizeBytes),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    val metaParts = buildList {
                        if (media.width > 0 && media.height > 0) add("${media.width}×${media.height}")
                        if (media.mediaType == MediaType.VIDEO && media.durationMs > 0L) {
                            add(formatDuration(media.durationMs))
                        }
                    }
                    if (metaParts.isNotEmpty()) {
                        Text(
                            text = metaParts.joinToString(" • "),
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    TextButton(
                        onClick = onChangeMedia,
                        contentPadding = PaddingValues(horizontal = 4.dp, vertical = 0.dp),
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("tools_change_media")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SwapHoriz,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Ganti Media", style = MaterialTheme.typography.labelMedium)
                    }
                }

                IconButton(
                    onClick = onClearMedia,
                    modifier = Modifier.testTag("tools_clear_media")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Hapus pilihan media",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
private fun PickerCard(
    title: String,
    subtitle: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    val shape = RoundedCornerShape(18.dp)
    Surface(
        modifier = modifier
            .height(124.dp)
            .adaptiveFocusHighlight(shape = shape, scaleOnFocus = 1.03f, borderWidth = 2.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = shape,
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(14.dp),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.size(44.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolsOptionsAndActions(
    state: ToolsUiState,
    onPhotoQualityChange: (Int) -> Unit,
    onPhotoResolutionChange: (PhotoResolutionPreset) -> Unit,
    onPhotoFormatChange: (PhotoFormat) -> Unit,
    onPhotoTargetSizeChange: (PhotoTargetSize) -> Unit,
    onVideoQualityChange: (VideoQualityPreset) -> Unit,
    onVideoTargetSizeChange: (VideoTargetSize) -> Unit,
    onVideoFormatChange: (VideoFormat) -> Unit,
    onCropRatioChange: (PhotoCropRatio) -> Unit,
    onRotate90: () -> Unit,
    onToggleFlip: () -> Unit,
    onResetTransform: () -> Unit,
    onStripExifChange: (Boolean) -> Unit,
    onStartProcess: () -> Unit,
    onCancelProcess: () -> Unit,
    onViewResult: () -> Unit,
    onShareResult: () -> Unit,
    onRepostResult: () -> Unit,
    onViewProcessedItem: (ToolProcessedResult) -> Unit,
    onRepostProcessedItem: (ToolProcessedResult) -> Unit
) {
    val media = state.selectedMedia
    if (media == null) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.Info,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = when (state.mode) {
                            ToolMode.COMPRESS -> "Atur kualitas, target KB/MB, atau pilih banyak foto (Batch)"
                            ToolMode.CONVERT -> "Pilih foto (JPG, WEBP, PNG) atau video (MP4, 3GP, WEBM)"
                            ToolMode.EDIT_SPLIT -> "Crop, putar, hapus EXIF foto, atau potong video jadi 30 detik"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Semua hasil otomatis tersimpan ke Galeri folder StatusKu dan muncul di tab Tersimpan.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
        return
    }

    if (media.mediaType == MediaType.PHOTO) {
        when (state.mode) {
            ToolMode.COMPRESS -> PhotoCompressControls(
                quality = state.photoQuality,
                resolution = state.photoResolution,
                targetSize = state.photoTargetSize,
                originalBytes = media.sizeBytes,
                estimatedBytes = state.estimatedPhotoBytes,
                isEstimating = state.isEstimating,
                onQualityChange = onPhotoQualityChange,
                onResolutionChange = onPhotoResolutionChange,
                onTargetSizeChange = onPhotoTargetSizeChange
            )
            ToolMode.CONVERT -> PhotoConvertControls(
                selectedFormat = state.photoFormat,
                quality = state.photoQuality,
                originalBytes = media.sizeBytes,
                estimatedBytes = state.estimatedPhotoBytes,
                isEstimating = state.isEstimating,
                onFormatChange = onPhotoFormatChange,
                onQualityChange = onPhotoQualityChange
            )
            ToolMode.EDIT_SPLIT -> PhotoEditControlsCard(
                media = media,
                cropRatio = state.cropRatio,
                rotateDegrees = state.rotateDegrees,
                flipHorizontal = state.flipHorizontal,
                stripExif = state.stripExif,
                format = state.photoFormat,
                quality = state.photoQuality,
                resolution = state.photoResolution,
                targetSize = state.photoTargetSize,
                estimatedBytes = state.estimatedPhotoBytes,
                isEstimating = state.isEstimating,
                onCropChange = onCropRatioChange,
                onRotate90 = onRotate90,
                onToggleFlip = onToggleFlip,
                onResetTransform = onResetTransform,
                onStripExifChange = onStripExifChange,
                onFormatChange = onPhotoFormatChange,
                onQualityChange = onPhotoQualityChange,
                onResolutionChange = onPhotoResolutionChange,
                onTargetSizeChange = onPhotoTargetSizeChange
            )
        }
    } else {
        when (state.mode) {
            ToolMode.COMPRESS -> VideoCompressControls(
                selectedPreset = state.videoQualityPreset,
                targetSize = state.videoTargetSize,
                durationMs = media.durationMs,
                onPresetChange = onVideoQualityChange,
                onTargetSizeChange = onVideoTargetSizeChange
            )
            ToolMode.CONVERT -> VideoConvertControls(
                selectedFormat = state.videoFormat,
                onFormatChange = onVideoFormatChange
            )
            ToolMode.EDIT_SPLIT -> VideoSplitSection(
                media = media,
                splitResult = state.splitResult,
                onViewSegment = onViewProcessedItem,
                onRepostSegment = onRepostProcessedItem
            )
        }
    }

    val ctaEnabled = !state.isProcessing &&
        !(state.mode == ToolMode.EDIT_SPLIT && media.mediaType == MediaType.VIDEO && media.durationMs <= 30_000L)

    val ctaLabel = when {
        state.mode == ToolMode.COMPRESS && media.mediaType == MediaType.PHOTO -> "Kompres Foto Sekarang"
        state.mode == ToolMode.COMPRESS && media.mediaType == MediaType.VIDEO -> "Kompres Video Sekarang"
        state.mode == ToolMode.CONVERT && media.mediaType == MediaType.PHOTO -> "Ubah ke ${state.photoFormat.label}"
        state.mode == ToolMode.CONVERT -> "Ubah ke ${state.videoFormat.label}"
        state.mode == ToolMode.EDIT_SPLIT && media.mediaType == MediaType.PHOTO -> "Simpan Hasil Edit"
        else -> "Potong per 30 Detik"
    }

    Button(
        onClick = onStartProcess,
        enabled = ctaEnabled,
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .height(52.dp)
            .adaptiveFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.02f, borderWidth = 2.dp)
            .testTag("tools_run_process")
    ) {
        Icon(
            imageVector = when (state.mode) {
                ToolMode.COMPRESS -> Icons.Rounded.Compress
                ToolMode.CONVERT -> Icons.Rounded.Transform
                ToolMode.EDIT_SPLIT -> Icons.Rounded.ContentCut
            },
            contentDescription = null,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = ctaLabel,
            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
        )
    }

    AnimatedVisibility(visible = state.isProcessing) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = state.progressLabel.ifBlank {
                            when (state.mode) {
                                ToolMode.COMPRESS -> "Sedang mengompres…"
                                ToolMode.CONVERT -> "Sedang mengonversi…"
                                ToolMode.EDIT_SPLIT -> "Sedang memproses…"
                            }
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (state.progress >= 0f) {
                        Text(
                            text = "${(state.progress * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                if (state.progress >= 0f) {
                    LinearProgressIndicator(
                        progress = { state.progress.coerceIn(0f, 1f) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                } else {
                    LinearProgressIndicator(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(99.dp))
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End
                ) {
                    TextButton(
                        onClick = onCancelProcess,
                        modifier = Modifier.testTag("tools_cancel_process")
                    ) {
                        Text("Batalkan", color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
    }

    state.errorMessage?.let { errorMsg ->
        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(16.dp),
            color = MaterialTheme.colorScheme.errorContainer,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f))
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(14.dp),
                verticalAlignment = Alignment.Top,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                    modifier = Modifier.size(20.dp)
                )
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Gagal memproses media",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                    Text(
                        text = errorMsg,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer
                    )
                }
            }
        }
    }

    state.lastResult?.let { result ->
        ToolResultCard(
            result = result,
            onView = onViewResult,
            onShare = onShareResult,
            onRepost = onRepostResult
        )
    }
}

@Composable
private fun PhotoCompressControls(
    quality: Int,
    resolution: PhotoResolutionPreset,
    targetSize: PhotoTargetSize,
    originalBytes: Long,
    estimatedBytes: Long,
    isEstimating: Boolean,
    onQualityChange: (Int) -> Unit,
    onResolutionChange: (PhotoResolutionPreset) -> Unit,
    onTargetSizeChange: (PhotoTargetSize) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            PhotoTargetSizeRow(
                selected = targetSize,
                onSelect = onTargetSizeChange
            )

            if (targetSize == PhotoTargetSize.NONE) {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Preset Kompresi",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    val presets = listOf(
                        40 to "Kecil",
                        70 to "Seimbang",
                        88 to "Tinggi"
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        presets.forEach { (presetQ, label) ->
                            val selected = quality == presetQ
                            FilterChip(
                                selected = selected,
                                onClick = { onQualityChange(presetQ) },
                                label = { Text("$label ($presetQ%)") },
                                shape = RoundedCornerShape(12.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("tools_photo_preset_$presetQ")
                            )
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kualitas Foto",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$quality%",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = quality.toFloat(),
                        onValueChange = { onQualityChange(it.roundToInt()) },
                        valueRange = 10f..100f,
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.testTag("tools_photo_quality_slider")
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Ukuran Maksimal (Resolusi)",
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    PhotoResolutionPreset.entries.forEach { preset ->
                        val selected = resolution == preset
                        FilterChip(
                            selected = selected,
                            onClick = { onResolutionChange(preset) },
                            label = { Text(preset.label) },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("tools_photo_res_${preset.name.lowercase()}")
                        )
                    }
                }
            }

            EstimateSizePill(
                originalBytes = originalBytes,
                estimatedBytes = estimatedBytes,
                isEstimating = isEstimating
            )
        }
    }
}

@Composable
private fun PhotoConvertControls(
    selectedFormat: PhotoFormat,
    quality: Int,
    originalBytes: Long,
    estimatedBytes: Long,
    isEstimating: Boolean,
    onFormatChange: (PhotoFormat) -> Unit,
    onQualityChange: (Int) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Pilih Format Tujuan",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )

            PhotoFormat.entries.forEach { format ->
                OptionSelectionRow(
                    title = format.label,
                    subtitle = format.subtitle,
                    selected = selectedFormat == format,
                    onClick = { onFormatChange(format) },
                    testTag = "tools_photo_format_${format.name.lowercase()}"
                )
            }

            if (selectedFormat.supportsQuality) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Kualitas Hasil",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = "$quality%",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = quality.toFloat(),
                        onValueChange = { onQualityChange(it.roundToInt()) },
                        valueRange = 10f..100f,
                        modifier = Modifier.testTag("tools_convert_quality_slider")
                    )
                }
            }

            EstimateSizePill(
                originalBytes = originalBytes,
                estimatedBytes = estimatedBytes,
                isEstimating = isEstimating
            )
        }
    }
}

@Composable
private fun VideoCompressControls(
    selectedPreset: VideoQualityPreset,
    targetSize: VideoTargetSize,
    durationMs: Long,
    onPresetChange: (VideoQualityPreset) -> Unit,
    onTargetSizeChange: (VideoTargetSize) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            VideoTargetSizeRow(
                selected = targetSize,
                durationMs = durationMs,
                onSelect = onTargetSizeChange
            )

            Text(
                text = "Atau Pilih Preset Kompresi",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            VideoQualityPreset.entries.forEach { preset ->
                OptionSelectionRow(
                    title = preset.label,
                    subtitle = preset.subtitle,
                    selected = targetSize == VideoTargetSize.NONE && selectedPreset == preset,
                    onClick = { onPresetChange(preset) },
                    testTag = "tools_video_preset_${preset.name.lowercase()}"
                )
            }
            Text(
                text = "Video dikompres ke MP4 (H.264) agar langsung kompatibel dengan WhatsApp & semua galeri.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun VideoConvertControls(
    selectedFormat: VideoFormat,
    onFormatChange: (VideoFormat) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Text(
                text = "Pilih Format Video Tujuan",
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            VideoFormat.entries.forEach { format ->
                OptionSelectionRow(
                    title = format.label,
                    subtitle = format.subtitle,
                    selected = selectedFormat == format,
                    onClick = { onFormatChange(format) },
                    testTag = "tools_video_format_${format.name.lowercase()}"
                )
            }
            if (selectedFormat == VideoFormat.WEBM || selectedFormat == VideoFormat.THREE_GPP) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Info,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = if (selectedFormat == VideoFormat.WEBM) {
                                "Konversi WEBM hanya mendukung video sumber dengan codec VP8/VP9. Untuk video H.264/HEVC gunakan MP4."
                            } else {
                                "Konversi 3GP menyesuaikan codec sumber yang kompatibel dengan kontainer 3GPP bawaan Android."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun OptionSelectionRow(
    title: String,
    subtitle: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    val shape = RoundedCornerShape(14.dp)
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveFocusHighlight(shape = shape, scaleOnFocus = 1.01f, borderWidth = 2.dp)
            .clip(shape)
            .clickable(onClick = onClick)
            .testTag(testTag),
        shape = shape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.75f)
        } else {
            MaterialTheme.colorScheme.surface
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
            }
            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Dipilih",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
private fun EstimateSizePill(
    originalBytes: Long,
    estimatedBytes: Long,
    isEstimating: Boolean
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = "Perkiraan ukuran",
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (isEstimating) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(14.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Menghitung…",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else if (estimatedBytes > 0L) {
                val pct = if (originalBytes > 0L) {
                    (((originalBytes - estimatedBytes).toDouble() / originalBytes.toDouble()) * 100.0).toInt()
                } else 0
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = MediaStoreHelper.formatFileSize(estimatedBytes),
                        style = MaterialTheme.typography.labelMedium.copy(
                            fontFamily = JetBrainsMono,
                            fontWeight = FontWeight.Bold
                        ),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    if (pct > 0) {
                        Surface(
                            shape = RoundedCornerShape(6.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = "Hemat $pct%",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (pct < 0) {
                        Text(
                            text = "+${-pct}%",
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ToolResultCard(
    result: ToolProcessedResult,
    onView: () -> Unit,
    onShare: () -> Unit,
    onRepost: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("tools_result_card"),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(22.dp)
                )
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = when (result.mode) {
                            ToolMode.COMPRESS -> "Berhasil Dikompres & Disimpan!"
                            ToolMode.CONVERT -> "Berhasil Dikonversi ke ${result.outputFormatLabel}!"
                            ToolMode.EDIT_SPLIT -> "Berhasil Diedit & Disimpan!"
                        },
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = result.fileName,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (result.mediaType == MediaType.PHOTO && result.originalUri != null) {
                BeforeAfterSliderCard(
                    originalUri = result.originalUri,
                    resultUri = result.savedUri,
                    originalSizeBytes = result.originalSizeBytes,
                    outputSizeBytes = result.outputSizeBytes
                )
            }

            Surface(
                shape = RoundedCornerShape(12.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = MediaStoreHelper.formatFileSize(result.originalSizeBytes),
                            style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = MediaStoreHelper.formatFileSize(result.outputSizeBytes),
                            style = MaterialTheme.typography.labelMedium.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.Bold
                            ),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    val savedPct = result.savedPercent
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MaterialTheme.colorScheme.primaryContainer
                    ) {
                        Text(
                            text = if (savedPct > 0) "Hemat $savedPct%" else result.outputFormatLabel,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontFamily = JetBrainsMono,
                                fontWeight = FontWeight.SemiBold
                            ),
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                }
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(
                    onClick = onView,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("tools_result_view")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Visibility,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lihat")
                }

                OutlinedButton(
                    onClick = onShare,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("tools_result_share")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan")
                }

                OutlinedButton(
                    onClick = onRepost,
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.outlinedButtonColors(
                        contentColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("tools_result_repost")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.Send,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Repost WA")
                }
            }
        }
    }
}

private fun formatDuration(durationMs: Long): String {
    val totalSeconds = (durationMs / 1000L).coerceAtLeast(0L)
    val minutes = totalSeconds / 60L
    val seconds = totalSeconds % 60L
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}
