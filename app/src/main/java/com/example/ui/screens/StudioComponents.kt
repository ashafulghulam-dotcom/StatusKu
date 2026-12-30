package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.OpenInNew
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.outlined.Visibility
import androidx.compose.material.icons.rounded.Audiotrack
import androidx.compose.material.icons.rounded.BrandingWatermark
import androidx.compose.material.icons.rounded.Chat
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Collections
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Videocam
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.data.media.MediaStoreHelper
import com.example.data.model.AudioExtractResult
import com.example.data.model.BatchToolResult
import com.example.data.model.QuoteAlign
import com.example.data.model.QuoteFontSize
import com.example.data.model.QuoteTheme
import com.example.data.model.SelectedToolMedia
import com.example.data.model.ToolProcessedResult
import com.example.data.model.WatermarkConfig
import com.example.data.model.WatermarkPosition
import com.example.data.model.WatermarkSize
import com.example.data.model.WhatsAppVariant
import com.example.ui.components.adaptiveFocusHighlight
import com.example.ui.theme.JetBrainsMono
import java.util.Locale
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DirectWhatsAppPane(
    countryCode: String,
    phoneNumber: String,
    message: String,
    variant: WhatsAppVariant,
    onCountryCodeChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onMessageChange: (String) -> Unit,
    onVariantChange: (WhatsAppVariant) -> Unit,
    onOpenChat: () -> Unit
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(40.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Chat,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
                Column {
                    Text(
                        text = "Chat Tanpa Simpan Nomor",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Buka obrolan WA langsung tanpa memenuhi kontak",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Target WhatsApp variant
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                WhatsAppVariant.entries.forEach { v ->
                    FilterChip(
                        selected = variant == v,
                        onClick = { onVariantChange(v) },
                        label = { Text(v.label) },
                        shape = RoundedCornerShape(12.dp),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                        ),
                        modifier = Modifier.testTag("studio_direct_variant_${v.name.lowercase()}")
                    )
                }
            }

            // Country codes + Phone field
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    listOf("62" to "ID +62", "60" to "MY +60", "65" to "SG +65", "1" to "US +1").forEach { (code, label) ->
                        FilterChip(
                            selected = countryCode == code,
                            onClick = { onCountryCodeChange(code) },
                            label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                            shape = RoundedCornerShape(10.dp),
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                                selectedLabelColor = MaterialTheme.colorScheme.onSecondaryContainer
                            )
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = countryCode,
                        onValueChange = onCountryCodeChange,
                        prefix = { Text("+") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .width(96.dp)
                            .testTag("studio_direct_cc_input")
                    )
                    OutlinedTextField(
                        value = phoneNumber,
                        onValueChange = onPhoneChange,
                        label = { Text("Nomor WhatsApp") },
                        placeholder = { Text("0812 3456 7890") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("studio_direct_phone_input")
                    )
                }
            }

            // Message input + quick templates
            OutlinedTextField(
                value = message,
                onValueChange = onMessageChange,
                label = { Text("Pesan Pembuka (Opsional)") },
                placeholder = { Text("Halo kak, mau tanya…") },
                minLines = 2,
                maxLines = 4,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("studio_direct_msg_input")
            )

            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "Template Cepat",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val templates = listOf(
                        "Halo, apakah ini masih tersedia?",
                        "Saya tertarik dengan status Anda.",
                        "Permisi kak, mau tanya info lebih lanjut.",
                        "Terima kasih banyak!"
                    )
                    templates.forEachIndexed { idx, tpl ->
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onMessageChange(tpl) }
                                .heightIn(min = 40.dp)
                                .testTag("studio_direct_tpl_$idx")
                        ) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                Text(
                                    text = tpl,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onOpenChat,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(52.dp)
                    .adaptiveFocusHighlight(shape = RoundedCornerShape(14.dp), scaleOnFocus = 1.02f, borderWidth = 2.dp)
                    .testTag("studio_direct_open_button")
            ) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.Send,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Mulai Chat di ${variant.label}",
                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun QuoteMakerPane(
    quoteText: String,
    author: String,
    theme: QuoteTheme,
    align: QuoteAlign,
    fontSize: QuoteFontSize,
    isSaving: Boolean,
    lastResult: ToolProcessedResult?,
    onTextChange: (String) -> Unit,
    onAuthorChange: (String) -> Unit,
    onThemeChange: (QuoteTheme) -> Unit,
    onAlignChange: (QuoteAlign) -> Unit,
    onFontSizeChange: (QuoteFontSize) -> Unit,
    onSave: () -> Unit,
    onViewResult: (ToolProcessedResult) -> Unit,
    onShareResult: (ToolProcessedResult) -> Unit,
    onRepostResult: (ToolProcessedResult) -> Unit
) {
    val startColor = Color(theme.startColorHex)
    val endColor = Color(theme.endColorHex)
    val textColor = Color(theme.textColorHex)
    val accentColor = Color(theme.accentColorHex)

    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        // Live 9:16 preview centered
        Box(
            modifier = Modifier.fillMaxWidth(),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .widthIn(max = 220.dp)
                    .fillMaxWidth(0.62f)
                    .aspectRatio(9f / 16f)
                    .clip(RoundedCornerShape(20.dp))
                    .background(Brush.linearGradient(listOf(startColor, endColor)))
                    .border(1.dp, MaterialTheme.colorScheme.outlineVariant, RoundedCornerShape(20.dp))
                    .padding(18.dp),
                contentAlignment = Alignment.Center
            ) {
                // Inner editorial frame
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .border(
                            width = 1.dp,
                            color = accentColor.copy(alpha = 0.25f),
                            shape = RoundedCornerShape(14.dp)
                        )
                        .padding(14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = if (align == QuoteAlign.CENTER) Alignment.CenterHorizontally else Alignment.Start,
                        verticalArrangement = Arrangement.Center,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = "“",
                            fontSize = 34.sp,
                            fontFamily = FontFamily.Serif,
                            fontWeight = FontWeight.Bold,
                            color = accentColor.copy(alpha = 0.55f),
                            lineHeight = 28.sp
                        )
                        Text(
                            text = quoteText.ifBlank { "Tulis kata mutiara, pengumuman, atau promo bisnismu di sini…" },
                            color = if (quoteText.isBlank()) textColor.copy(alpha = 0.55f) else textColor,
                            fontSize = when (fontSize) {
                                QuoteFontSize.SMALL -> 12.sp
                                QuoteFontSize.MEDIUM -> 14.sp
                                QuoteFontSize.LARGE -> 17.sp
                            },
                            fontWeight = FontWeight.Bold,
                            textAlign = if (align == QuoteAlign.CENTER) TextAlign.Center else TextAlign.Start,
                            lineHeight = when (fontSize) {
                                QuoteFontSize.SMALL -> 16.sp
                                QuoteFontSize.MEDIUM -> 19.sp
                                QuoteFontSize.LARGE -> 22.sp
                            },
                            maxLines = 10,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (author.isNotBlank()) {
                            Spacer(modifier = Modifier.height(10.dp))
                            Box(
                                modifier = Modifier
                                    .width(28.dp)
                                    .height(2.dp)
                                    .clip(RoundedCornerShape(99.dp))
                                    .background(accentColor.copy(alpha = 0.7f))
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "— ${author.trim()}",
                                color = accentColor.copy(alpha = 0.9f),
                                fontSize = 11.sp,
                                textAlign = if (align == QuoteAlign.CENTER) TextAlign.Center else TextAlign.Start
                            )
                        }
                    }
                }
            }
        }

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
                // Theme swatches
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Tema Gradasi",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        QuoteTheme.entries.forEach { t ->
                            val selected = t == theme
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onThemeChange(t) }
                                    .padding(4.dp)
                                    .testTag("studio_quote_theme_${t.name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(Brush.linearGradient(listOf(Color(t.startColorHex), Color(t.endColorHex))))
                                        .border(
                                            width = if (selected) 3.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (selected) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Dipilih",
                                            tint = Color(t.textColorHex),
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = t.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = quoteText,
                    onValueChange = onTextChange,
                    label = { Text("Teks Status / Quote") },
                    placeholder = { Text("Awali hari dengan langkah kecil yang konsisten…") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_quote_text_input")
                )

                OutlinedTextField(
                    value = author,
                    onValueChange = onAuthorChange,
                    label = { Text("Penulis / @Username / Toko (Opsional)") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_quote_author_input")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        QuoteAlign.entries.forEach { a ->
                            FilterChip(
                                selected = align == a,
                                onClick = { onAlignChange(a) },
                                label = { Text(a.label) },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuoteFontSize.entries.forEach { sz ->
                            FilterChip(
                                selected = fontSize == sz,
                                onClick = { onFontSizeChange(sz) },
                                label = { Text(sz.label) },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }

                Button(
                    onClick = onSave,
                    enabled = !isSaving && quoteText.trim().isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("studio_quote_save_button")
                ) {
                    if (isSaving) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp,
                            color = MaterialTheme.colorScheme.onPrimary
                        )
                    } else {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, modifier = Modifier.size(20.dp))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isSaving) "Membuat Gambar HD…" else "Simpan HD (1080×1920)",
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                    )
                }
            }
        }

        lastResult?.let { res ->
            StudioQuickResultCard(
                title = "Kartu Quote 9:16 Disimpan!",
                subtitle = "${res.fileName} • ${MediaStoreHelper.formatFileSize(res.outputSizeBytes)}",
                onView = { onViewResult(res) },
                onShare = { onShareResult(res) },
                onRepost = { onRepostResult(res) }
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatermarkBatchPane(
    uris: List<Uri>,
    config: WatermarkConfig,
    isProcessing: Boolean,
    progress: Float,
    progressText: String,
    result: BatchToolResult?,
    onPickPhotos: () -> Unit,
    onClearPhotos: () -> Unit,
    onTextChange: (String) -> Unit,
    onPositionChange: (WatermarkPosition) -> Unit,
    onSizeChange: (WatermarkSize) -> Unit,
    onOpacityChange: (Float) -> Unit,
    onLightTextChange: (Boolean) -> Unit,
    onBackdropChange: (Boolean) -> Unit,
    onStartWatermark: () -> Unit,
    onCancel: () -> Unit,
    onViewItem: (ToolProcessedResult) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (uris.isEmpty()) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onPickPhotos)
                    .testTag("studio_wm_pick_button"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.BrandingWatermark,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Pilih 1–20 Foto untuk Watermark",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ideal untuk katalog UMKM, reseller, & kreator konten",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return
        }

        // Live preview on first photo
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(220.dp)
                .clip(RoundedCornerShape(18.dp))
                .background(MaterialTheme.colorScheme.surfaceContainerHigh)
        ) {
            AsyncImage(
                model = uris.first(),
                contentDescription = "Pratinjau watermark",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            val wmLabel = config.text.trim().ifBlank { "@tokokamu" }
            val wmTextColor = if (config.isLightText) {
                Color.White.copy(alpha = config.opacity)
            } else {
                Color.Black.copy(alpha = config.opacity)
            }
            val wmBgColor = if (config.showBackdrop) {
                if (config.isLightText) Color.Black.copy(alpha = config.opacity * 0.48f)
                else Color.White.copy(alpha = config.opacity * 0.6f)
            } else Color.Transparent
            val wmSp = when (config.size) {
                WatermarkSize.SMALL -> 11.sp
                WatermarkSize.MEDIUM -> 14.sp
                WatermarkSize.LARGE -> 18.sp
            }

            if (config.position == WatermarkPosition.TILE) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .rotate(-22f),
                    verticalArrangement = Arrangement.SpaceEvenly,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    repeat(3) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            repeat(2) {
                                Text(
                                    text = wmLabel,
                                    color = wmTextColor.copy(alpha = config.opacity * 0.55f),
                                    fontSize = wmSp,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            } else {
                val align = when (config.position) {
                    WatermarkPosition.TOP_START -> Alignment.TopStart
                    WatermarkPosition.TOP_END -> Alignment.TopEnd
                    WatermarkPosition.BOTTOM_START -> Alignment.BottomStart
                    WatermarkPosition.BOTTOM_END -> Alignment.BottomEnd
                    else -> Alignment.Center
                }
                Box(
                    modifier = Modifier
                        .align(align)
                        .padding(12.dp)
                        .clip(RoundedCornerShape(99.dp))
                        .background(wmBgColor)
                        .padding(horizontal = 10.dp, vertical = 4.dp)
                ) {
                    Text(
                        text = wmLabel,
                        color = wmTextColor,
                        fontSize = wmSp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }
            }
        }

        // Thumbnails + Controls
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
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Collections, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                        Text("${uris.size} Foto Dipilih", style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold))
                    }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(onClick = onPickPhotos, modifier = Modifier.heightIn(min = 48.dp)) { Text("Ganti") }
                        IconButton(onClick = onClearPhotos, modifier = Modifier.testTag("studio_wm_clear")) {
                            Icon(Icons.Rounded.Close, contentDescription = "Hapus pilihan foto")
                        }
                    }
                }

                OutlinedTextField(
                    value = config.text,
                    onValueChange = onTextChange,
                    label = { Text("Teks Watermark / Nama Brand") },
                    placeholder = { Text("@tokokamu") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("studio_wm_text_input")
                )

                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Posisi", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        WatermarkPosition.entries.forEach { pos ->
                            FilterChip(
                                selected = config.position == pos,
                                onClick = { onPositionChange(pos) },
                                label = { Text(pos.label) },
                                shape = RoundedCornerShape(10.dp)
                            )
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    WatermarkSize.entries.forEach { sz ->
                        FilterChip(
                            selected = config.size == sz,
                            onClick = { onSizeChange(sz) },
                            label = { Text(sz.label) },
                            shape = RoundedCornerShape(10.dp)
                        )
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    FilterChip(
                        selected = config.isLightText,
                        onClick = { onLightTextChange(true) },
                        label = { Text("Putih") },
                        shape = RoundedCornerShape(10.dp)
                    )
                    FilterChip(
                        selected = !config.isLightText,
                        onClick = { onLightTextChange(false) },
                        label = { Text("Hitam") },
                        shape = RoundedCornerShape(10.dp)
                    )
                }

                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Transparansi", style = MaterialTheme.typography.labelLarge)
                        Text(
                            text = "${(config.opacity * 100f).roundToInt()}%",
                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Slider(
                        value = config.opacity,
                        onValueChange = onOpacityChange,
                        valueRange = 0.2f..1f
                    )
                }

                if (config.position != WatermarkPosition.TILE) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onBackdropChange(!config.showBackdrop) }
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("Latar belakang pil transparan", style = MaterialTheme.typography.bodyMedium)
                        Switch(checked = config.showBackdrop, onCheckedChange = onBackdropChange)
                    }
                }

                Button(
                    onClick = onStartWatermark,
                    enabled = !isProcessing && config.text.trim().isNotEmpty(),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("studio_wm_start_button")
                ) {
                    Icon(Icons.Rounded.BrandingWatermark, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Pasang Watermark (${uris.size} Foto)", fontWeight = FontWeight.SemiBold)
                }

                AnimatedVisibility(visible = isProcessing) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            Text(progressText, style = MaterialTheme.typography.bodySmall)
                            Text("${(progress * 100f).roundToInt()}%", style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono))
                        }
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp))
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = onCancel) { Text("Batalkan", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }

        result?.let { wmRes ->
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("studio_wm_result_card"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Text(
                            text = "${wmRes.successCount}/${wmRes.totalCount} Foto Ber-watermark Disimpan!",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.onPrimaryContainer
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        wmRes.savedItems.take(12).forEach { item ->
                            AsyncImage(
                                model = item.savedUri,
                                contentDescription = item.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .clickable { onViewItem(item) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AudioExtractPane(
    sourceVideo: SelectedToolMedia?,
    isExtracting: Boolean,
    progress: Float,
    errorMessage: String?,
    result: AudioExtractResult?,
    onPickVideo: () -> Unit,
    onClearVideo: () -> Unit,
    onStartExtract: () -> Unit,
    onCancel: () -> Unit,
    onPlayInApp: (AudioExtractResult) -> Unit,
    onOpenExternal: (AudioExtractResult) -> Unit,
    onShare: (AudioExtractResult) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        if (sourceVideo == null) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(148.dp)
                    .clip(RoundedCornerShape(18.dp))
                    .clickable(onClick = onPickVideo)
                    .testTag("studio_audio_pick_video"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
            ) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(16.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier.size(46.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = Icons.Rounded.Audiotrack,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(10.dp))
                    Text(
                        text = "Pilih Video untuk Ekstrak Audio",
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Ambil suara asli (M4A/AAC) tanpa menurunkan kualitas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            return
        }

        Surface(
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(18.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(68.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                        contentAlignment = Alignment.Center
                    ) {
                        AsyncImage(
                            model = sourceVideo.uri,
                            contentDescription = sourceVideo.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                        Icon(
                            imageVector = Icons.Rounded.Videocam,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = sourceVideo.fileName,
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        val durSec = (sourceVideo.durationMs / 1000L).coerceAtLeast(0L)
                        val durText = String.format(Locale.US, "%d:%02d", durSec / 60, durSec % 60)
                        Text(
                            text = "${MediaStoreHelper.formatFileSize(sourceVideo.sizeBytes)} • $durText",
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onClearVideo, modifier = Modifier.testTag("studio_audio_clear")) {
                        Icon(Icons.Rounded.Close, contentDescription = "Hapus video")
                    }
                }

                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(Icons.Outlined.Info, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.size(16.dp))
                        Text(
                            text = "File audio disimpan langsung ke folder Music/StatusKu (.m4a) dan juga muncul di tab Tersimpan (filter Audio).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Button(
                    onClick = onStartExtract,
                    enabled = !isExtracting,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(52.dp)
                        .testTag("studio_audio_start_button")
                ) {
                    Icon(Icons.Rounded.GraphicEq, contentDescription = null, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Ekstrak Audio (M4A)", fontWeight = FontWeight.SemiBold)
                }

                AnimatedVisibility(visible = isExtracting) {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        LinearProgressIndicator(
                            progress = { progress.coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(99.dp))
                        )
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                            TextButton(onClick = onCancel) { Text("Batalkan", color = MaterialTheme.colorScheme.error) }
                        }
                    }
                }
            }
        }

        errorMessage?.let { err ->
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.35f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(modifier = Modifier.padding(14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Icon(Icons.Outlined.ErrorOutline, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                }
            }
        }

        result?.let { audioRes ->
            Surface(
                modifier = Modifier.fillMaxWidth().testTag("studio_audio_result_card"),
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Audio Berhasil Diekstrak!",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${audioRes.fileName} • ${MediaStoreHelper.formatFileSize(audioRes.sizeBytes)}",
                                style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Button(
                            onClick = { onPlayInApp(audioRes) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp).testTag("studio_audio_play_inapp")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Putar")
                        }
                        OutlinedButton(
                            onClick = { onOpenExternal(audioRes) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Pemutar Lain")
                        }
                        OutlinedButton(
                            onClick = { onShare(audioRes) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Bagikan")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StudioQuickResultCard(
    title: String,
    subtitle: String,
    onView: () -> Unit,
    onShare: () -> Unit,
    onRepost: () -> Unit,
    testTag: String = "studio_quote_result_card"
) {
    Surface(
        modifier = Modifier.fillMaxWidth().testTag(testTag),
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f))
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.CheckCircle, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Column {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer
                    )
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall.copy(fontFamily = JetBrainsMono),
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Button(onClick = onView, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Outlined.Visibility, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Lihat")
                }
                OutlinedButton(onClick = onShare, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp)) {
                    Icon(Icons.Outlined.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Bagikan")
                }
                OutlinedButton(onClick = onRepost, shape = RoundedCornerShape(12.dp), modifier = Modifier.height(48.dp)) {
                    Icon(Icons.AutoMirrored.Rounded.Send, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Repost WA")
                }
            }
        }
    }
}
