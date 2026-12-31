package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AudioExtractResult
import com.example.data.model.BgFillPreset
import com.example.data.model.BgRemoveEngine
import com.example.data.model.QrTheme
import com.example.data.model.QuoteAlign
import com.example.data.model.QuoteFontSize
import com.example.data.model.QuoteTheme
import com.example.data.model.ScanFilter
import com.example.data.model.ScanPdfResult
import com.example.data.model.StickerConfig
import com.example.data.model.StickerShape
import com.example.data.model.StudioTool
import com.example.data.model.ToolProcessedResult
import com.example.data.model.WatermarkPosition
import com.example.data.model.WatermarkSize
import com.example.data.model.WhatsAppVariant
import com.example.ui.components.adaptiveFocusHighlight
import com.example.ui.components.computeAdaptiveSpec
import com.example.ui.components.rememberIsTelevision
import com.example.ui.theme.HeroBadgeHighlight
import com.example.ui.theme.HeroGradientEnd
import com.example.ui.theme.HeroGradientMid
import com.example.ui.theme.HeroGradientStart
import com.example.ui.viewmodel.StudioUiState

private data class StudioToolMeta(
    val tool: StudioTool,
    val title: String,
    val subtitle: String,
    val icon: ImageVector
)

private val StudioToolItems = listOf(
    StudioToolMeta(StudioTool.DIRECT_CHAT, "Direct WA", "Chat instan", Icons.Rounded.Chat),
    StudioToolMeta(StudioTool.STICKER_MAKER, "Stiker WA", "512×512 WebP", Icons.Rounded.EmojiEmotions),
    StudioToolMeta(StudioTool.BG_REMOVER, "Hapus BG", "Otomatis ML Kit", Icons.Rounded.AutoFixHigh),
    StudioToolMeta(StudioTool.CAM_SCANNER, "CamScanner", "Scan & PDF", Icons.Rounded.DocumentScanner),
    StudioToolMeta(StudioTool.QR_CODE, "QR Code", "Link ke PNG", Icons.Rounded.QrCode2),
    StudioToolMeta(StudioTool.QUOTE_MAKER, "Quote 9:16", "Kartu status", Icons.Rounded.FormatQuote),
    StudioToolMeta(StudioTool.WATERMARK, "Watermark", "Batch 20 foto", Icons.Rounded.BrandingWatermark),
    StudioToolMeta(StudioTool.AUDIO_EXTRACT, "Audio M4A", "Ekstrak video", Icons.Rounded.Audiotrack)
)

@Composable
fun StudioScreen(
    state: StudioUiState,
    onSelectTool: (StudioTool) -> Unit,
    // Direct WA
    onCountryCodeChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onDirectMessageChange: (String) -> Unit,
    onDirectVariantChange: (WhatsAppVariant) -> Unit,
    onOpenDirectChat: () -> Unit,
    // QR Code Maker
    onQrLinkChange: (String) -> Unit,
    onQrLabelChange: (String) -> Unit,
    onQrThemeChange: (QrTheme) -> Unit,
    onQrIncludeCardFrameChange: (Boolean) -> Unit,
    onSaveQr: () -> Unit,
    // Sticker WA Ekspres
    onPickStickerPhoto: () -> Unit,
    onClearStickerPhoto: () -> Unit,
    onStickerShapeChange: (StickerShape) -> Unit,
    onStickerWhiteBorderChange: (Boolean) -> Unit,
    onStickerBorderWidthChange: (Int) -> Unit,
    onStickerTopTextChange: (String) -> Unit,
    onStickerBottomTextChange: (String) -> Unit,
    onRenderStickerPreview: suspend (Uri, StickerConfig) -> Bitmap?,
    onSaveSticker: () -> Unit,
    // Penghapus Background
    onPickBgPhoto: () -> Unit,
    onClearBgPhoto: () -> Unit,
    onBgEngineChange: (BgRemoveEngine) -> Unit,
    onBgToleranceChange: (Int) -> Unit,
    onBgFillPresetChange: (BgFillPreset) -> Unit,
    onRetryBgProcess: () -> Unit,
    onSaveBg: () -> Unit,
    onSendBgToSticker: (ToolProcessedResult) -> Unit,
    // CamScanner
    onLaunchCameraScan: () -> Unit,
    onPickScanPhotos: () -> Unit,
    onClearScanPhotos: () -> Unit,
    onScanFilterChange: (ScanFilter) -> Unit,
    onRotateScan90: () -> Unit,
    onScanExportPdfChange: (Boolean) -> Unit,
    onRenderScanPreview: suspend (Uri, ScanFilter, Int) -> Bitmap?,
    onSaveScannedPhotos: () -> Unit,
    onOpenScanPdf: (ScanPdfResult) -> Unit,
    onShareScanPdf: (ScanPdfResult) -> Unit,
    // Quote Maker
    onQuoteTextChange: (String) -> Unit,
    onQuoteAuthorChange: (String) -> Unit,
    onQuoteThemeChange: (QuoteTheme) -> Unit,
    onQuoteAlignChange: (QuoteAlign) -> Unit,
    onQuoteFontSizeChange: (QuoteFontSize) -> Unit,
    onSaveQuote: () -> Unit,
    // Watermark Batch
    onPickWatermarkPhotos: () -> Unit,
    onClearWatermarkPhotos: () -> Unit,
    onWatermarkTextChange: (String) -> Unit,
    onWatermarkPositionChange: (WatermarkPosition) -> Unit,
    onWatermarkSizeChange: (WatermarkSize) -> Unit,
    onWatermarkOpacityChange: (Float) -> Unit,
    onWatermarkLightTextChange: (Boolean) -> Unit,
    onWatermarkBackdropChange: (Boolean) -> Unit,
    onStartWatermark: () -> Unit,
    onCancelWatermark: () -> Unit,
    // Audio Extract
    onPickAudioVideo: () -> Unit,
    onClearAudioVideo: () -> Unit,
    onStartAudioExtract: () -> Unit,
    onCancelAudioExtract: () -> Unit,
    onPlayAudioInApp: (AudioExtractResult) -> Unit,
    onOpenAudioExternal: (AudioExtractResult) -> Unit,
    onShareAudio: (AudioExtractResult) -> Unit,
    // Shared result actions
    onViewResult: (ToolProcessedResult) -> Unit,
    onShareResult: (ToolProcessedResult) -> Unit,
    onRepostResult: (ToolProcessedResult) -> Unit,
    modifier: Modifier = Modifier
) {
    val isTv = rememberIsTelevision()
    var showBentoGrid by rememberSaveable { mutableStateOf(true) }
    val activeMeta = StudioToolItems.firstOrNull { it.tool == state.activeTool } ?: StudioToolItems.first()

    val renderActivePane: @Composable () -> Unit = {
        when (state.activeTool) {
                    StudioTool.DIRECT_CHAT -> DirectWhatsAppPane(
                        countryCode = state.countryCode,
                        phoneNumber = state.phoneNumber,
                        message = state.directMessage,
                        variant = state.directVariant,
                        onCountryCodeChange = onCountryCodeChange,
                        onPhoneChange = onPhoneChange,
                        onMessageChange = onDirectMessageChange,
                        onVariantChange = onDirectVariantChange,
                        onOpenChat = onOpenDirectChat
                    )

                    StudioTool.STICKER_MAKER -> StickerMakerPane(
                        sourceUri = state.stickerSourceUri,
                        config = state.stickerConfig,
                        isSaving = state.isSavingSticker,
                        lastResult = state.lastStickerResult,
                        onPickPhoto = onPickStickerPhoto,
                        onClearPhoto = onClearStickerPhoto,
                        onShapeChange = onStickerShapeChange,
                        onWhiteBorderChange = onStickerWhiteBorderChange,
                        onBorderWidthChange = onStickerBorderWidthChange,
                        onTopTextChange = onStickerTopTextChange,
                        onBottomTextChange = onStickerBottomTextChange,
                        onRenderPreview = onRenderStickerPreview,
                        onSave = onSaveSticker,
                        onViewResult = onViewResult,
                        onShareResult = onShareResult,
                        onRepostResult = onRepostResult
                    )

                    StudioTool.BG_REMOVER -> BgRemoverPane(
                        sourceUri = state.bgSourceUri,
                        engine = state.bgEngine,
                        tolerance = state.bgTolerance,
                        fillPreset = state.bgFillPreset,
                        cutoutBitmap = state.bgCutoutBitmap,
                        isProcessing = state.isRemovingBg,
                        isSaving = state.isSavingBg,
                        errorMessage = state.bgError,
                        lastResult = state.lastBgResult,
                        onPickPhoto = onPickBgPhoto,
                        onClearPhoto = onClearBgPhoto,
                        onEngineChange = onBgEngineChange,
                        onToleranceChange = onBgToleranceChange,
                        onFillPresetChange = onBgFillPresetChange,
                        onRetryProcess = onRetryBgProcess,
                        onSave = onSaveBg,
                        onSendToSticker = onSendBgToSticker,
                        onViewResult = onViewResult,
                        onShareResult = onShareResult,
                        onRepostResult = onRepostResult
                    )

                    StudioTool.CAM_SCANNER -> CamScannerPane(
                        photoUris = state.scanPhotoUris,
                        filter = state.scanFilter,
                        rotationDeg = state.scanRotationDeg,
                        exportPdf = state.scanExportPdf,
                        isProcessing = state.isScanningProcessing,
                        progress = state.scanProgress,
                        progressText = state.scanProgressText,
                        lastResult = state.lastScanResult,
                        onLaunchCameraScan = onLaunchCameraScan,
                        onPickPhotos = onPickScanPhotos,
                        onClearPhotos = onClearScanPhotos,
                        onFilterChange = onScanFilterChange,
                        onRotate90 = onRotateScan90,
                        onExportPdfChange = onScanExportPdfChange,
                        onRenderPreview = onRenderScanPreview,
                        onSaveScannedPhotos = onSaveScannedPhotos,
                        onOpenPdf = onOpenScanPdf,
                        onSharePdf = onShareScanPdf,
                        onViewPage = onViewResult
                    )

                    StudioTool.QR_CODE -> QrCodeMakerPane(
                        linkInput = state.qrLinkInput,
                        labelInput = state.qrLabelInput,
                        theme = state.qrTheme,
                        includeCardFrame = state.qrIncludeCardFrame,
                        isSaving = state.isSavingQr,
                        lastResult = state.lastQrResult,
                        onLinkChange = onQrLinkChange,
                        onLabelChange = onQrLabelChange,
                        onThemeChange = onQrThemeChange,
                        onIncludeCardFrameChange = onQrIncludeCardFrameChange,
                        onSave = onSaveQr,
                        onViewResult = onViewResult,
                        onShareResult = onShareResult,
                        onRepostResult = onRepostResult
                    )

                    StudioTool.QUOTE_MAKER -> QuoteMakerPane(
                        quoteText = state.quoteText,
                        author = state.quoteAuthor,
                        theme = state.quoteTheme,
                        align = state.quoteAlign,
                        fontSize = state.quoteFontSize,
                        isSaving = state.isSavingQuote,
                        lastResult = state.lastQuoteResult,
                        onTextChange = onQuoteTextChange,
                        onAuthorChange = onQuoteAuthorChange,
                        onThemeChange = onQuoteThemeChange,
                        onAlignChange = onQuoteAlignChange,
                        onFontSizeChange = onQuoteFontSizeChange,
                        onSave = onSaveQuote,
                        onViewResult = onViewResult,
                        onShareResult = onShareResult,
                        onRepostResult = onRepostResult
                    )

                    StudioTool.WATERMARK -> WatermarkBatchPane(
                        uris = state.watermarkUris,
                        config = state.watermarkConfig,
                        isProcessing = state.isWatermarking,
                        progress = state.watermarkProgress,
                        progressText = state.watermarkProgressText,
                        result = state.watermarkResult,
                        onPickPhotos = onPickWatermarkPhotos,
                        onClearPhotos = onClearWatermarkPhotos,
                        onTextChange = onWatermarkTextChange,
                        onPositionChange = onWatermarkPositionChange,
                        onSizeChange = onWatermarkSizeChange,
                        onOpacityChange = onWatermarkOpacityChange,
                        onLightTextChange = onWatermarkLightTextChange,
                        onBackdropChange = onWatermarkBackdropChange,
                        onStartWatermark = onStartWatermark,
                        onCancel = onCancelWatermark,
                        onViewItem = onViewResult
                    )

                    StudioTool.AUDIO_EXTRACT -> AudioExtractPane(
                        sourceVideo = state.audioSourceVideo,
                        isExtracting = state.isExtractingAudio,
                        progress = state.audioProgress,
                        errorMessage = state.audioError,
                        result = state.lastAudioResult,
                        onPickVideo = onPickAudioVideo,
                        onClearVideo = onClearAudioVideo,
                        onStartExtract = onStartAudioExtract,
                        onCancel = onCancelAudioExtract,
                        onPlayInApp = onPlayAudioInApp,
                        onOpenExternal = onOpenAudioExternal,
                        onShare = onShareAudio
                    )
        }
    }

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptive = computeAdaptiveSpec(maxWidth, maxHeight, isTv)

        if (adaptive.useTwoPaneSocial) {
            // Executive Two-Pane Master-Detail Studio layout for Tablet / Laptop / TV
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = adaptive.horizontalPadding, vertical = adaptive.verticalPadding),
                horizontalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                Column(
                    modifier = Modifier
                        .width(276.dp)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    StudioHeroBanner(compact = true)
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = "Semua Alat (${StudioToolItems.size})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                    StudioToolItems.forEach { meta ->
                        StudioBentoCard(
                            meta = meta,
                            selected = state.activeTool == meta.tool,
                            onClick = { onSelectTool(meta.tool) },
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                    Spacer(modifier = Modifier.height(20.dp))
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 720.dp)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        StudioActiveToolBanner(meta = activeMeta)
                        renderActivePane()
                        Spacer(modifier = Modifier.height(28.dp))
                    }
                }
            }
        } else {
            // Modern Compact Phone Layout with collapsible 2-column Bento grid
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
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    StudioHeroBanner(compact = false)

                    // Collapsible Bento Hub header pill
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { showBentoGrid = !showBentoGrid }
                            .testTag("studio_toggle_bento_grid")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(34.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.GridView,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Pilih Alat Studio",
                                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Aktif: ${activeMeta.title} • ${activeMeta.subtitle}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                shape = RoundedCornerShape(99.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = if (showBentoGrid) "Ciutkan" else "Lihat 8",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Icon(
                                        imageVector = if (showBentoGrid) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }

                    AnimatedVisibility(
                        visible = showBentoGrid,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut()
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            StudioToolItems.chunked(2).forEach { pair ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    pair.forEach { meta ->
                                        StudioBentoCard(
                                            meta = meta,
                                            selected = state.activeTool == meta.tool,
                                            onClick = { onSelectTool(meta.tool) },
                                            modifier = Modifier.weight(1f)
                                        )
                                    }
                                    if (pair.size == 1) {
                                        Spacer(modifier = Modifier.weight(1f))
                                    }
                                }
                            }
                        }
                    }

                    StudioActiveToolBanner(meta = activeMeta)

                    renderActivePane()

                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }
}

@Composable
private fun StudioHeroBanner(compact: Boolean) {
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
                .padding(horizontal = if (compact) 16.dp else 20.dp, vertical = if (compact) 16.dp else 18.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 10.dp)) {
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
                            text = "8 Alat Offline • Bebas Iklan",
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
                            .size(if (compact) 40.dp else 44.dp)
                            .clip(RoundedCornerShape(14.dp))
                            .background(Color.White.copy(alpha = 0.18f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(if (compact) 22.dp else 24.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = if (compact) "Studio Kreator" else "Studio Kreator & Utilitas WA",
                            style = if (compact) {
                                MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                            } else {
                                MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                            },
                            color = Color.White
                        )
                        Text(
                            text = if (compact) {
                                "Semua proses lokal & aman."
                            } else {
                                "Buat stiker, hapus background, scan dokumen PDF, QR Code, hingga ekstrak audio."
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

@Composable
private fun StudioBentoCard(
    meta: StudioToolMeta,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardShape = RoundedCornerShape(16.dp)
    Surface(
        shape = cardShape,
        color = if (selected) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLowest
        },
        border = BorderStroke(
            width = if (selected) 1.5.dp else 1.dp,
            color = if (selected) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.outlineVariant
            }
        ),
        modifier = modifier
            .heightIn(min = 64.dp)
            .adaptiveFocusHighlight(shape = cardShape, scaleOnFocus = 1.02f, borderWidth = 2.dp)
            .clip(cardShape)
            .clickable(onClick = onClick)
            .testTag("studio_tool_${meta.tool.name.lowercase()}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(38.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(
                        if (selected) {
                            MaterialTheme.colorScheme.primary
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerLow
                        }
                    ),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = meta.icon,
                    contentDescription = null,
                    tint = if (selected) {
                        MaterialTheme.colorScheme.onPrimary
                    } else {
                        MaterialTheme.colorScheme.primary
                    },
                    modifier = Modifier.size(20.dp)
                )
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = meta.title,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold
                        ),
                        color = if (selected) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Alat aktif",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }
                }
                Text(
                    text = meta.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (selected) {
                        MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    },
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun StudioActiveToolBanner(meta: StudioToolMeta) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 2.dp, vertical = 2.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(
            modifier = Modifier
                .size(28.dp)
                .clip(CircleShape)
                .background(MaterialTheme.colorScheme.primaryContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = meta.icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
        }
        Text(
            text = meta.title,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Surface(
            shape = RoundedCornerShape(99.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Text(
                text = meta.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
            )
        }
    }
}

