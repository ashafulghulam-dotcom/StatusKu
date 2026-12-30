package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.FormatQuote
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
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
import com.example.ui.components.computeAdaptiveSpec
import com.example.ui.components.rememberIsTelevision
import com.example.ui.viewmodel.StudioUiState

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

    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptive = computeAdaptiveSpec(maxWidth, maxHeight, isTv)

        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.TopCenter
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = if (adaptive.useTwoPaneSocial) 820.dp else 640.dp)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = adaptive.horizontalPadding, vertical = adaptive.verticalPadding),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Header card
                Surface(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(20.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.16f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(44.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(24.dp)
                                )
                            }
                        }
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Studio Kreator & Utilitas WA",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Shield,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = "Stiker WA • Hapus BG • CamScanner • QR • Quote • Audio",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                // Studio Tool Switcher chips
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StudioTool.entries.forEach { tool ->
                        val selected = state.activeTool == tool
                        val icon = when (tool) {
                            StudioTool.DIRECT_CHAT -> Icons.Rounded.Chat
                            StudioTool.STICKER_MAKER -> Icons.Rounded.EmojiEmotions
                            StudioTool.BG_REMOVER -> Icons.Rounded.AutoFixHigh
                            StudioTool.CAM_SCANNER -> Icons.Rounded.DocumentScanner
                            StudioTool.QR_CODE -> Icons.Rounded.QrCode2
                            StudioTool.QUOTE_MAKER -> Icons.Rounded.FormatQuote
                            StudioTool.WATERMARK -> Icons.Rounded.BrandingWatermark
                            StudioTool.AUDIO_EXTRACT -> Icons.Rounded.Audiotrack
                        }
                        FilterChip(
                            selected = selected,
                            onClick = { onSelectTool(tool) },
                            leadingIcon = {
                                Icon(
                                    imageVector = icon,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                            },
                            label = {
                                Text(
                                    text = tool.label,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("studio_tool_${tool.name.lowercase()}")
                        )
                    }
                }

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

                Spacer(modifier = Modifier.height(28.dp))
            }
        }
    }
}
