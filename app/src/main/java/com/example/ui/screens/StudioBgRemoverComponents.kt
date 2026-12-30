package com.example.ui.screens

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.rounded.AddPhotoAlternate
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.data.media.MediaStoreHelper
import com.example.data.model.BgFillPreset
import com.example.data.model.BgRemoveEngine
import com.example.data.model.ToolProcessedResult
import com.example.ui.theme.JetBrainsMono

@Composable
fun BgRemoverPane(
    sourceUri: Uri?,
    engine: BgRemoveEngine,
    tolerance: Int,
    fillPreset: BgFillPreset,
    cutoutBitmap: Bitmap?,
    isProcessing: Boolean,
    isSaving: Boolean,
    errorMessage: String?,
    lastResult: ToolProcessedResult?,
    onPickPhoto: () -> Unit,
    onClearPhoto: () -> Unit,
    onEngineChange: (BgRemoveEngine) -> Unit,
    onToleranceChange: (Int) -> Unit,
    onFillPresetChange: (BgFillPreset) -> Unit,
    onRetryProcess: () -> Unit,
    onSave: () -> Unit,
    onSendToSticker: (ToolProcessedResult) -> Unit,
    onViewResult: (ToolProcessedResult) -> Unit,
    onShareResult: (ToolProcessedResult) -> Unit,
    onRepostResult: (ToolProcessedResult) -> Unit
) {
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
                                imageVector = Icons.Rounded.AutoFixHigh,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Text(
                        text = "Penghapus Background",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                    )
                    Text(
                        text = "Hapus latar belakang foto orang atau produk otomatis di perangkat (ML Kit), atau pakai mode Warna Latar untuk hasil cepat offline. Simpan sebagai PNG transparan atau langsung jadikan stiker WA.",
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
                            .testTag("studio_bg_pick_button")
                    ) {
                        Icon(Icons.Rounded.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Pilih Foto", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
            return
        }

        // Live Cutout Preview
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 320.dp)
                    .fillMaxWidth()
                    .aspectRatio(1f)
                    .clip(RoundedCornerShape(22.dp))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(22.dp))
                    .testTag("studio_bg_preview")
            ) {
                if (fillPreset.colorHex != null) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color(fillPreset.colorHex))
                    )
                } else {
                    CheckerboardBackdrop(modifier = Modifier.fillMaxSize())
                }

                when {
                    cutoutBitmap != null -> {
                        Image(
                            bitmap = cutoutBitmap.asImageBitmap(),
                            contentDescription = "Hasil hapus background",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                    else -> {
                        AsyncImage(
                            model = sourceUri,
                            contentDescription = "Foto asli",
                            contentScale = ContentScale.Fit,
                            modifier = Modifier.fillMaxSize()
                        )
                    }
                }

                if (isProcessing) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.45f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CircularProgressIndicator(color = Color.White)
                            Text(
                                text = if (engine == BgRemoveEngine.AUTO_MLKIT) "Memisahkan subjek…" else "Menghapus warna latar…",
                                style = MaterialTheme.typography.labelLarge,
                                color = Color.White
                            )
                        }
                    }
                }
            }
        }

        if (errorMessage != null) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f)
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(
                            imageVector = Icons.Outlined.ErrorOutline,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (engine == BgRemoveEngine.AUTO_MLKIT) {
                        OutlinedButton(
                            onClick = { onEngineChange(BgRemoveEngine.COLOR_CHROMA) },
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Coba Mode Warna Latar (Offline)")
                        }
                    }
                }
            }
        }

        // Controls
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
                        text = "Mode Penghapusan",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold)
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onPickPhoto, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Ganti")
                        }
                        IconButton(onClick = onClearPhoto, modifier = Modifier.testTag("studio_bg_clear")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus foto")
                        }
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BgRemoveEngine.entries.forEach { mode ->
                        FilterChip(
                            selected = engine == mode,
                            onClick = { onEngineChange(mode) },
                            label = { Text(mode.label) },
                            shape = RoundedCornerShape(10.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                            ),
                            modifier = Modifier.testTag("studio_bg_engine_${mode.name.lowercase()}")
                        )
                    }
                }

                if (engine == BgRemoveEngine.COLOR_CHROMA) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text("Toleransi warna latar", style = MaterialTheme.typography.labelLarge)
                            Text(
                                text = "$tolerance",
                                style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                        Slider(
                            value = tolerance.toFloat(),
                            onValueChange = { onToleranceChange(it.toInt()) },
                            valueRange = 12f..90f
                        )
                        OutlinedButton(
                            onClick = onRetryProcess,
                            enabled = !isProcessing,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("studio_bg_apply_chroma")
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Terapkan Toleransi")
                        }
                    }
                }

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Ganti Latar Belakang", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        BgFillPreset.entries.forEach { preset ->
                            val selected = fillPreset == preset
                            FilterChip(
                                selected = selected,
                                onClick = { onFillPresetChange(preset) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(
                                                preset.colorHex?.let { Color(it) } ?: Color.LightGray
                                            )
                                            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = if (preset == BgFillPreset.BLACK || preset == BgFillPreset.EMERALD) Color.White else Color.Black,
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                },
                                label = { Text(preset.label) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("studio_bg_fill_${preset.name.lowercase()}")
                            )
                        }
                    }
                }

                Button(
                    onClick = onSave,
                    enabled = cutoutBitmap != null && !isProcessing && !isSaving,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("studio_bg_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menyimpan PNG…")
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan Hasil (PNG)", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        lastResult?.let { bgRes ->
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                StudioQuickResultCard(
                    title = "Background Berhasil Dihapus!",
                    subtitle = "${bgRes.fileName} • ${MediaStoreHelper.formatFileSize(bgRes.outputSizeBytes)}",
                    onView = { onViewResult(bgRes) },
                    onShare = { onShareResult(bgRes) },
                    onRepost = { onRepostResult(bgRes) },
                    testTag = "studio_bg_result_card"
                )
                OutlinedButton(
                    onClick = { onSendToSticker(bgRes) },
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("studio_bg_to_sticker_button")
                ) {
                    Icon(Icons.Rounded.EmojiEmotions, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Jadikan Stiker WA Ekspres", fontWeight = FontWeight.SemiBold)
                }
            }
        }
    }
}
