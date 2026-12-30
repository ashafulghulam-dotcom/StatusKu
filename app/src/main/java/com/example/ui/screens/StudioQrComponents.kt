package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.ContentPaste
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.QrCode2
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.media.MediaStoreHelper
import com.example.data.media.QrCodeGenerator
import com.example.data.model.QrTheme
import com.example.data.model.ToolProcessedResult
import com.example.ui.theme.JetBrainsMono
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

@Composable
fun QrCodeMakerPane(
    linkInput: String,
    labelInput: String,
    theme: QrTheme,
    includeCardFrame: Boolean,
    isSaving: Boolean,
    lastResult: ToolProcessedResult?,
    onLinkChange: (String) -> Unit,
    onLabelChange: (String) -> Unit,
    onThemeChange: (QrTheme) -> Unit,
    onIncludeCardFrameChange: (Boolean) -> Unit,
    onSave: () -> Unit,
    onViewResult: (ToolProcessedResult) -> Unit,
    onShareResult: (ToolProcessedResult) -> Unit,
    onRepostResult: (ToolProcessedResult) -> Unit
) {
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    val normalizedPayload = remember(linkInput) {
        QrCodeGenerator.normalizeQrPayload(linkInput)
    }

    var previewBitmap by remember { mutableStateOf<android.graphics.Bitmap?>(null) }
    var previewError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(normalizedPayload, theme) {
        if (normalizedPayload.isEmpty()) {
            previewBitmap = null
            previewError = null
            return@LaunchedEffect
        }
        val rendered = withContext(Dispatchers.Default) {
            runCatching {
                QrCodeGenerator.renderPlainQrBitmap(
                    payload = normalizedPayload,
                    theme = theme,
                    targetSizePx = 560
                )
            }
        }
        rendered.onSuccess { bmp ->
            previewBitmap = bmp
            previewError = null
        }.onFailure { err ->
            previewBitmap = null
            previewError = err.localizedMessage ?: "Gagal membuat QR code."
        }
    }

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Input card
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
                OutlinedTextField(
                    value = linkInput,
                    onValueChange = onLinkChange,
                    label = { Text("Tautan / Link") },
                    placeholder = { Text("contoh: instagram.com/namakamu") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                    },
                    trailingIcon = {
                        if (linkInput.isNotEmpty()) {
                            IconButton(
                                onClick = { onLinkChange("") },
                                modifier = Modifier.testTag("studio_qr_clear_link")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Hapus tautan"
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_qr_link_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedButton(
                        onClick = {
                            val pasted = clipboard.getText()?.text?.trim().orEmpty()
                            if (pasted.isNotEmpty()) {
                                onLinkChange(pasted)
                            }
                        },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("studio_qr_paste_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.ContentPaste,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tempel")
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        val quickPrefixes = listOf(
                            "WA" to "https://wa.me/62",
                            "IG" to "https://instagram.com/",
                            "TikTok" to "https://tiktok.com/@",
                            "Web" to "https://"
                        )
                        quickPrefixes.forEach { (chipLabel, prefix) ->
                            FilterChip(
                                selected = false,
                                onClick = { onLinkChange(prefix) },
                                label = { Text(chipLabel, style = MaterialTheme.typography.labelMedium) },
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.testTag("studio_qr_prefix_${chipLabel.lowercase()}")
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = labelInput,
                    onValueChange = onLabelChange,
                    label = { Text("Judul pada kartu (opsional)") },
                    placeholder = { Text("contoh: Katalog Toko / Scan WA") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_qr_label_input")
                )
            }
        }

        // Live QR Preview Card
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            val cardBg = if (includeCardFrame) Color(theme.cardBgHex) else Color(theme.bgColorHex)
            val accent = Color(theme.accentHex)
            val subtitle = Color(theme.subtitleHex)

            Surface(
                modifier = Modifier
                    .widthIn(max = 300.dp)
                    .fillMaxWidth()
                    .testTag("studio_qr_preview_card"),
                shape = RoundedCornerShape(24.dp),
                color = cardBg,
                border = BorderStroke(1.dp, accent.copy(alpha = 0.2f)),
                tonalElevation = 1.dp
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 22.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (includeCardFrame && labelInput.isNotBlank()) {
                        Text(
                            text = labelInput.trim(),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = accent,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(1f)
                            .clip(RoundedCornerShape(18.dp))
                            .background(Color(theme.bgColorHex))
                            .border(1.dp, accent.copy(alpha = 0.14f), RoundedCornerShape(18.dp))
                            .padding(12.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val bmp = previewBitmap
                        when {
                            bmp != null -> {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "Pratinjau QR code untuk $normalizedPayload",
                                    contentScale = ContentScale.Fit,
                                    filterQuality = FilterQuality.None,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            previewError != null -> {
                                Text(
                                    text = previewError.orEmpty(),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error,
                                    textAlign = TextAlign.Center
                                )
                            }
                            else -> {
                                Column(
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.QrCode2,
                                        contentDescription = null,
                                        tint = accent.copy(alpha = 0.35f),
                                        modifier = Modifier.size(64.dp)
                                    )
                                    Text(
                                        text = "Tempel atau ketik link\nuntuk melihat QR Code",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = subtitle.copy(alpha = 0.8f),
                                        textAlign = TextAlign.Center
                                    )
                                }
                            }
                        }
                    }

                    if (includeCardFrame && normalizedPayload.isNotEmpty()) {
                        Text(
                            text = normalizedPayload.removePrefix("https://").removePrefix("http://"),
                            style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMono),
                            color = subtitle,
                            textAlign = TextAlign.Center,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = "PINDAI DENGAN KAMERA",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = subtitle.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }

        // Appearance & Save Controls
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
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Warna QR Code", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        QrTheme.entries.forEach { preset ->
                            val selected = theme == preset
                            FilterChip(
                                selected = selected,
                                onClick = { onThemeChange(preset) },
                                leadingIcon = {
                                    Box(
                                        modifier = Modifier
                                            .size(16.dp)
                                            .clip(CircleShape)
                                            .background(Color(preset.fgColorHex))
                                            .border(1.dp, Color(preset.bgColorHex), CircleShape),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = Color(preset.bgColorHex),
                                                modifier = Modifier.size(11.dp)
                                            )
                                        }
                                    }
                                },
                                label = { Text(preset.label) },
                                shape = RoundedCornerShape(10.dp),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                modifier = Modifier.testTag("studio_qr_theme_${preset.name.lowercase()}")
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onIncludeCardFrameChange(!includeCardFrame) }
                        .padding(vertical = 2.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Simpan dengan bingkai kartu",
                            style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium)
                        )
                        Text(
                            text = if (includeCardFrame) "Kartu 1080×1320 PNG lengkap dengan judul & link" else "QR polos tajam 1024×1024 PNG siap cetak/stiker",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = includeCardFrame,
                        onCheckedChange = onIncludeCardFrameChange,
                        modifier = Modifier.testTag("studio_qr_frame_switch")
                    )
                }

                Button(
                    onClick = onSave,
                    enabled = !isSaving && normalizedPayload.isNotEmpty() && previewError == null,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("studio_qr_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Menyimpan…")
                    } else {
                        Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(20.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Simpan QR Code (PNG)", fontWeight = FontWeight.SemiBold)
                    }
                }
            }
        }

        lastResult?.let { qrRes ->
            StudioQuickResultCard(
                title = "QR Code Disimpan ke Galeri!",
                subtitle = "${qrRes.fileName} • ${MediaStoreHelper.formatFileSize(qrRes.outputSizeBytes)}",
                onView = { onViewResult(qrRes) },
                onShare = { onShareResult(qrRes) },
                onRepost = { onRepostResult(qrRes) },
                testTag = "studio_qr_result_card"
            )
        }
    }
}
