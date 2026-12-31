package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.media.MediaStoreHelper
import com.example.data.model.StickerConfig
import com.example.data.model.StickerShape
import com.example.data.model.ToolProcessedResult
import com.example.ui.theme.JetBrainsMono
import kotlin.math.ceil

@Composable
internal fun CheckerboardBackdrop(
    modifier: Modifier = Modifier,
    squareSizeDp: Float = 12f
) {
    val lightColor = Color(0xFFF3F4F6)
    val darkColor = Color(0xFFD1D5DB)
    Canvas(modifier = modifier) {
        val step = (squareSizeDp * density).coerceAtLeast(8f)
        val cols = ceil(size.width / step).toInt()
        val rows = ceil(size.height / step).toInt()
        for (r in 0..rows) {
            for (c in 0..cols) {
                val color = if ((r + c) % 2 == 0) lightColor else darkColor
                drawRect(
                    color = color,
                    topLeft = Offset(c * step, r * step),
                    size = Size(step, step)
                )
            }
        }
    }
}

@Composable
fun StickerMakerPane(
    sourceUri: Uri?,
    config: StickerConfig,
    isSaving: Boolean,
    lastResult: ToolProcessedResult?,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onShapeChange: (StickerShape) -> Unit,
    onWhiteBorderChange: (Boolean) -> Unit,
    onBorderWidthChange: (Int) -> Unit,
    onTopTextChange: (String) -> Unit,
    onBottomTextChange: (String) -> Unit,
    onRenderPreview: suspend (Uri, StickerConfig) -> Bitmap?,
    onSave: () -> Unit,
    onViewResult: (ToolProcessedResult) -> Unit,
    onShareResult: (ToolProcessedResult) -> Unit,
    onRepostResult: (ToolProcessedResult) -> Unit
) {
    var previewBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRendering by remember { mutableStateOf(false) }

    LaunchedEffect(sourceUri, config) {
        if (sourceUri == null) {
            previewBitmap = null
            isRendering = false
            return@LaunchedEffect
        }
        isRendering = true
        previewBitmap = onRenderPreview(sourceUri, config)
        isRendering = false
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (sourceUri == null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(64.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEmotions,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Text(
                        text = "Stiker WA Ekspres",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Ubah foto menjadi stiker WhatsApp 512×512 WebP (target ≤ 100 KB) dengan potongan bulat, polaroid, border putih, dan teks meme tebal.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = onPickPhoto,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("studio_sticker_pick_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pilih Foto untuk Stiker", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            return
        }

        // Live transparent checkerboard preview
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 280.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .testTag("studio_sticker_preview")
            ) {
                CheckerboardBackdrop(modifier = Modifier.fillMaxSize())
                val bmp = previewBitmap
                when {
                    bmp != null -> {
                        Image(
                            bitmap = bmp.asImageBitmap(),
                            contentDescription = "Pratinjau stiker WhatsApp 512×512",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    isRendering -> {
                        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
                    }
                    else -> {
                        Text(
                            text = "Gagal memuat pratinjau foto.\nCoba pilih foto lain.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier
                                .align(Alignment.Center)
                                .padding(16.dp)
                        )
                    }
                }
            }
        }

        // Controls card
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
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Pengaturan Stiker 512×512 WebP",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onPickPhoto, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Ganti")
                        }
                        IconButton(
                            onClick = onClearPhoto,
                            modifier = Modifier.testTag("studio_sticker_clear")
                        ) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus foto stiker")
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Bentuk Potongan", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        StickerShape.entries.forEach { shape ->
                            FilterChip(
                                selected = config.shape == shape,
                                onClick = { onShapeChange(shape) },
                                label = { Text(shape.label) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("studio_sticker_shape_${shape.name.lowercase()}")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onWhiteBorderChange(!config.whiteBorder) }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Border putih stiker",
                        style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                    )
                    Switch(
                        checked = config.whiteBorder,
                        onCheckedChange = onWhiteBorderChange,
                        modifier = Modifier.testTag("studio_sticker_border_switch")
                    )
                }

                if (config.whiteBorder && config.shape != StickerShape.POLAROID) {
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Ketebalan border", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "${config.borderWidthPx} px",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = config.borderWidthPx.toFloat(),
                            onValueChange = { onBorderWidthChange(it.toInt()) },
                            valueRange = 4f..24f
                        )
                    }
                }

                OutlinedTextField(
                    value = config.topText,
                    onValueChange = onTopTextChange,
                    label = { Text("Teks meme atas (opsional)") },
                    placeholder = { Text("contoh: MANTAP JIWA") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_sticker_top_text")
                )

                OutlinedTextField(
                    value = config.bottomText,
                    onValueChange = onBottomTextChange,
                    label = {
                        Text(
                            if (config.shape == StickerShape.POLAROID) "Caption polaroid (opsional)"
                            else "Teks meme bawah (opsional)"
                        )
                    },
                    placeholder = { Text("contoh: AUTO GASPOL") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_sticker_bottom_text")
                )

                Button(
                    onClick = onSave,
                    enabled = !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("studio_sticker_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menyimpan WebP…")
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan Stiker 512×512 (WebP)", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        lastResult?.let { stkRes ->
            val kb = (stkRes.outputSizeBytes / 1024L).coerceAtLeast(1L)
            StudioQuickResultCard(
                title = "Stiker WA Siap Dipakai!",
                subtitle = "512×512 WebP • $kb KB (${MediaStoreHelper.formatFileSize(stkRes.outputSizeBytes)})",
                onView = { onViewResult(stkRes) },
                onShare = { onShareResult(stkRes) },
                onRepost = { onRepostResult(stkRes) },
                testTag = "studio_sticker_result_card"
            )
        }
    }
}
