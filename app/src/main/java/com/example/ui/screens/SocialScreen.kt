package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Clear
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Link
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.db.LinkHistoryEntity
import com.example.data.media.MediaStoreHelper
import com.example.data.model.AnalyzedMedia
import com.example.data.model.DownloadTaskState
import com.example.data.model.MediaType
import com.example.data.model.SocialUiResult
import com.example.ui.components.ActiveDownloadCard
import com.example.ui.components.adaptiveFocusHighlight
import com.example.ui.components.computeAdaptiveSpec
import com.example.ui.components.rememberIsTelevision
import com.example.ui.theme.HeroBadgeHighlight
import com.example.ui.theme.HeroOverlayEnd
import com.example.ui.theme.HeroOverlayMid
import com.example.ui.theme.HeroOverlayStart
import com.example.ui.theme.JetBrainsMono
import com.example.ui.theme.MediaBadgeBackdrop

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SocialScreen(
    urlInput: String,
    result: SocialUiResult,
    downloadTask: DownloadTaskState,
    history: List<LinkHistoryEntity>,
    onUrlChange: (String) -> Unit,
    onAnalyzeClick: () -> Unit,
    onDownloadMedia: (AnalyzedMedia) -> Unit,
    onDownloadAll: (List<AnalyzedMedia>) -> Unit = { list -> list.firstOrNull()?.let(onDownloadMedia) },
    onCancelDownload: () -> Unit,
    onOpenExternal: (String) -> Unit,
    onImportFromGallery: () -> Unit,
    onHistoryClick: (String) -> Unit,
    onDeleteHistory: (Long) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = rememberIsTelevision()
    val clipboard = LocalClipboardManager.current

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptive = computeAdaptiveSpec(maxWidth, maxHeight, isTv)

        if (adaptive.useTwoPaneSocial) {
            // Canonical Two-Pane Supporting Layout for Tablet Landscape, Laptop & Smart TV
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(
                        horizontal = adaptive.horizontalPadding,
                        vertical = adaptive.verticalPadding
                    ),
                horizontalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                // Left primary pane: Hero + URL input + Active download
                LazyColumn(
                    modifier = Modifier
                        .weight(1.1f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item { SocialHeroBanner(isLarge = true) }
                    item {
                        SocialUrlInputCard(
                            urlInput = urlInput,
                            isAnalyzing = result is SocialUiResult.Analyzing,
                            isDownloading = downloadTask.isActive,
                            onUrlChange = onUrlChange,
                            onPasteClick = {
                                clipboard.getText()?.text?.let { onUrlChange(it.trim()) }
                            },
                            onAnalyzeClick = onAnalyzeClick
                        )
                    }
                    item {
                        AnimatedVisibility(visible = downloadTask.isActive) {
                            ActiveDownloadCard(
                                state = downloadTask,
                                onCancel = onCancelDownload
                            )
                        }
                    }
                }

                // Right supporting pane: Result preview/error + Link history
                LazyColumn(
                    modifier = Modifier
                        .weight(0.95f)
                        .fillMaxHeight(),
                    contentPadding = PaddingValues(vertical = 8.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item {
                        SocialResultSection(
                            result = result,
                            isDownloading = downloadTask.isActive,
                            onDownloadMedia = onDownloadMedia,
                            onDownloadAll = onDownloadAll,
                            onOpenExternal = onOpenExternal,
                            onImportFromGallery = onImportFromGallery
                        )
                    }
                    if (history.isNotEmpty()) {
                        item {
                            HistoryHeaderRow(onClearHistory = onClearHistory)
                        }
                        items(items = history, key = { it.id }) { entry ->
                            HistoryItemRow(
                                entry = entry,
                                onClick = { onHistoryClick(entry.url) },
                                onDelete = { onDeleteHistory(entry.id) }
                            )
                        }
                    } else if (result is SocialUiResult.Idle) {
                        item { QuickShareTipCard() }
                    }
                }
            }
        } else {
            // Single-column fluid layout for Phone & Portrait Tablet
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 640.dp),
                    contentPadding = PaddingValues(
                        horizontal = adaptive.horizontalPadding,
                        vertical = 12.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    item { SocialHeroBanner(isLarge = false) }
                    item {
                        SocialUrlInputCard(
                            urlInput = urlInput,
                            isAnalyzing = result is SocialUiResult.Analyzing,
                            isDownloading = downloadTask.isActive,
                            onUrlChange = onUrlChange,
                            onPasteClick = {
                                clipboard.getText()?.text?.let { onUrlChange(it.trim()) }
                            },
                            onAnalyzeClick = onAnalyzeClick
                        )
                    }
                    item {
                        AnimatedVisibility(visible = downloadTask.isActive) {
                            ActiveDownloadCard(
                                state = downloadTask,
                                onCancel = onCancelDownload
                            )
                        }
                    }
                    item {
                        SocialResultSection(
                            result = result,
                            isDownloading = downloadTask.isActive,
                            onDownloadMedia = onDownloadMedia,
                            onDownloadAll = onDownloadAll,
                            onOpenExternal = onOpenExternal,
                            onImportFromGallery = onImportFromGallery
                        )
                    }
                    if (history.isNotEmpty()) {
                        item { HistoryHeaderRow(onClearHistory = onClearHistory) }
                        items(items = history, key = { it.id }) { entry ->
                            HistoryItemRow(
                                entry = entry,
                                onClick = { onHistoryClick(entry.url) },
                                onDelete = { onDeleteHistory(entry.id) }
                            )
                        }
                    } else {
                        item { QuickShareTipCard() }
                    }
                    item { Spacer(modifier = Modifier.height(24.dp)) }
                }
            }
        }
    }
}

@Composable
private fun SocialHeroBanner(isLarge: Boolean) {
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_social_hero_1798633157810)
    } else null

    Surface(
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.fillMaxWidth()
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(if (isLarge) 168.dp else 148.dp)
        ) {
            AsyncImage(
                model = R.drawable.img_social_hero_1798633157810,
                contentDescription = null,
                placeholder = previewPainter,
                error = previewPainter,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.horizontalGradient(
                            colors = listOf(
                                HeroOverlayStart,
                                HeroOverlayMid,
                                HeroOverlayEnd
                            )
                        )
                    )
            )
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(if (isLarge) 24.dp else 20.dp),
                verticalArrangement = Arrangement.Center
            ) {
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
                            text = "Bebas Iklan • Tanpa Login",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = stringResource(R.string.social_hero_title),
                    style = if (isLarge) MaterialTheme.typography.headlineLarge else MaterialTheme.typography.headlineMedium,
                    color = Color.White
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Tempel tautan media sosial atau URL file langsung (.mp4, .jpg, .png) untuk disimpan cepat.",
                    style = if (isLarge) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodySmall,
                    color = Color.White.copy(alpha = 0.88f),
                    maxLines = 2
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SocialUrlInputCard(
    urlInput: String,
    isAnalyzing: Boolean,
    isDownloading: Boolean,
    onUrlChange: (String) -> Unit,
    onPasteClick: () -> Unit,
    onAnalyzeClick: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            OutlinedTextField(
                value = urlInput,
                onValueChange = onUrlChange,
                placeholder = {
                    Text(
                        text = stringResource(R.string.social_url_hint),
                        style = MaterialTheme.typography.bodyMedium
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Outlined.Link,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                },
                trailingIcon = {
                    if (urlInput.isNotBlank()) {
                        IconButton(
                            onClick = { onUrlChange("") },
                            modifier = Modifier.testTag("clear_url_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Clear,
                                contentDescription = stringResource(R.string.cd_clear_url)
                            )
                        }
                    } else {
                        IconButton(
                            onClick = onPasteClick,
                            modifier = Modifier.testTag("paste_url_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.ContentPaste,
                                contentDescription = stringResource(R.string.cd_paste_url),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                },
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMono),
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Uri,
                    imeAction = ImeAction.Go
                ),
                keyboardActions = KeyboardActions(onGo = { onAnalyzeClick() }),
                shape = RoundedCornerShape(14.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = MaterialTheme.colorScheme.primary,
                    unfocusedBorderColor = MaterialTheme.colorScheme.outline
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("social_url_input")
            )

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = onPasteClick,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(50.dp)
                        .testTag("paste_clipboard_chip_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.ContentPaste,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Tempel", maxLines = 1, softWrap = false)
                }

                Button(
                    onClick = onAnalyzeClick,
                    enabled = !isAnalyzing && !isDownloading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("analyze_url_button")
                ) {
                    if (isAnalyzing) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Memeriksa…", maxLines = 1)
                    } else {
                        Icon(
                            imageVector = Icons.Outlined.Download,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.social_analyze_btn), maxLines = 1)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("MP4 / WebM", "JPG / PNG", "Instagram", "TikTok", "X", "Facebook", "Pinterest", "Threads")
                    .forEach { tag ->
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow
                        ) {
                            Text(
                                text = tag,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                    }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SocialResultSection(
    result: SocialUiResult,
    isDownloading: Boolean,
    onDownloadMedia: (AnalyzedMedia) -> Unit,
    onDownloadAll: (List<AnalyzedMedia>) -> Unit,
    onOpenExternal: (String) -> Unit,
    onImportFromGallery: () -> Unit
) {
    when (result) {
        is SocialUiResult.Preview -> {
            AnalyzedMediaCard(
                media = result.media,
                alternatives = result.alternatives,
                isDownloading = isDownloading,
                onDownload = onDownloadMedia,
                onDownloadAll = onDownloadAll,
                onOpenExternal = { onOpenExternal(result.media.originalUrl) }
            )
        }
        is SocialUiResult.Error -> {
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("social_error_card")
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = result.message,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onErrorContainer
                        )
                    }
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = result.detail,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(14.dp))
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (result.openableUrl != null) {
                            OutlinedButton(
                                onClick = { onOpenExternal(result.openableUrl) },
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Buka Browser", maxLines = 1, softWrap = false)
                            }
                        }
                        OutlinedButton(
                            onClick = onImportFromGallery,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.PhotoLibrary,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Impor Galeri", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }
        else -> Unit
    }
}

@Composable
private fun HistoryHeaderRow(onClearHistory: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Icon(
                imageVector = Icons.Outlined.History,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp)
            )
            Text(
                text = stringResource(R.string.social_history_title),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
        TextButton(
            onClick = onClearHistory,
            modifier = Modifier.testTag("clear_history_button")
        ) {
            Text("Bersihkan")
        }
    }
}

@Composable
private fun QuickShareTipCard() {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.primaryContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Outlined.Link,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Tips Cepat: Pakai Tombol Bagikan",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "Bagikan tautan atau file foto/video langsung dari aplikasi lain ke StatusKu untuk langsung menyimpannya.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AnalyzedMediaCard(
    media: AnalyzedMedia,
    alternatives: List<AnalyzedMedia>,
    isDownloading: Boolean,
    onDownload: (AnalyzedMedia) -> Unit,
    onDownloadAll: (List<AnalyzedMedia>) -> Unit,
    onOpenExternal: () -> Unit
) {
    val allItems = listOf(media) + alternatives
    val isCarouselPhotos = alternatives.isNotEmpty() && allItems.all { it.mediaType == MediaType.PHOTO }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.4f)),
        tonalElevation = 2.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("analyzed_media_card")
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            if (media.thumbnailUrl != null) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainer)
                ) {
                    AsyncImage(
                        model = media.thumbnailUrl,
                        contentDescription = media.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                    if (media.mediaType == MediaType.VIDEO) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .align(Alignment.Center)
                                .clip(CircleShape)
                                .background(MediaBadgeBackdrop),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PlayArrow,
                                contentDescription = "Video",
                                tint = Color.White,
                                modifier = Modifier.size(28.dp)
                            )
                        }
                    }
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = MediaBadgeBackdrop,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(10.dp)
                    ) {
                        Text(
                            text = buildString {
                                append(media.platform.displayName)
                                append(" • ")
                                if (isCarouselPhotos) {
                                    append("${allItems.size} Foto")
                                } else {
                                    append(media.qualityLabel ?: media.fileExtension.uppercase())
                                }
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(12.dp))
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = when {
                        isCarouselPhotos -> "${allItems.size} Foto Siap Diunduh"
                        media.mediaType == MediaType.VIDEO -> "Video Siap Diunduh"
                        else -> "Foto Siap Diunduh"
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary
                )
                if (media.estimatedSizeBytes > 0L) {
                    Text(
                        text = "• ${MediaStoreHelper.formatFileSize(media.estimatedSizeBytes)}",
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = media.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Spacer(modifier = Modifier.height(14.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Button(
                    onClick = {
                        if (isCarouselPhotos) onDownloadAll(allItems) else onDownload(media)
                    },
                    enabled = !isDownloading,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                        .testTag("download_media_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Download,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = when {
                            isCarouselPhotos -> "Unduh Semua (${allItems.size})"
                            !media.qualityLabel.isNullOrBlank() && alternatives.isNotEmpty() ->
                                "Unduh ${media.qualityLabel}"
                            else -> stringResource(R.string.social_download_btn)
                        },
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1
                    )
                }
                IconButton(
                    onClick = onOpenExternal,
                    modifier = Modifier
                        .size(50.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerLow)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Outlined.OpenInNew,
                        contentDescription = "Buka tautan asli",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (!isCarouselPhotos && alternatives.isNotEmpty()) {
                Spacer(modifier = Modifier.height(8.dp))
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    alternatives.forEach { alt ->
                        OutlinedButton(
                            onClick = { onDownload(alt) },
                            enabled = !isDownloading,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Download,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Unduh ${alt.qualityLabel ?: alt.fileExtension.uppercase()}",
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HistoryItemRow(
    entry: LinkHistoryEntity,
    onClick: () -> Unit,
    onDelete: () -> Unit
) {
    val rowShape = RoundedCornerShape(14.dp)
    Surface(
        shape = rowShape,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier
            .fillMaxWidth()
            .adaptiveFocusHighlight(shape = rowShape, scaleOnFocus = 1.015f, borderWidth = 2.dp)
            .clip(rowShape)
            .clickable(onClick = onClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 14.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (entry.mediaType == MediaType.VIDEO.name) {
                        Icons.Outlined.VideoLibrary
                    } else {
                        Icons.Outlined.PhotoLibrary
                    },
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.size(20.dp)
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.platform} • ${MediaStoreHelper.formatRelativeTime(entry.createdAt)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            IconButton(
                onClick = onDelete,
                modifier = Modifier.testTag("delete_history_${entry.id}")
            ) {
                Icon(
                    imageVector = Icons.Outlined.DeleteOutline,
                    contentDescription = stringResource(R.string.cd_delete),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
