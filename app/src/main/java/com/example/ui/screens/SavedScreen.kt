package com.example.ui.screens

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.FolderCopy
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.StarOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.db.SavedMediaEntity
import com.example.data.media.MediaStoreHelper
import com.example.data.model.MediaSortOption
import com.example.data.model.MediaSource
import com.example.data.model.MediaType
import com.example.data.model.SavedFilter
import com.example.ui.components.CompactSearchBar
import com.example.ui.components.EmptyIllustrationState
import com.example.ui.components.MediaGridCard
import com.example.ui.components.SortDropdownButton
import com.example.ui.components.computeAdaptiveSpec
import com.example.ui.components.rememberIsTelevision
import com.example.ui.theme.JetBrainsMono
import com.example.ui.viewmodel.SavedUiState

@Composable
fun SavedScreen(
    state: SavedUiState,
    onFilterChange: (SavedFilter) -> Unit,
    onSortChange: (MediaSortOption) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onItemClick: (SavedMediaEntity) -> Unit,
    onItemLongClick: (SavedMediaEntity) -> Unit,
    onToggleFavorite: (SavedMediaEntity) -> Unit,
    onSendToTools: (SavedMediaEntity) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onDeleteSelected: (deleteFromGallery: Boolean) -> Unit,
    onGoToStatusTab: () -> Unit,
    onImportFromGallery: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showSearch by remember { mutableStateOf(state.searchQuery.isNotEmpty()) }

    val isTv = rememberIsTelevision()
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptive = computeAdaptiveSpec(maxWidth, maxHeight, isTv)
        val columns = adaptive.gridColumns

        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(visible = state.isSelectionMode) {
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = onClearSelection,
                            modifier = Modifier.testTag("saved_clear_selection")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "${state.selectedIds.size} dipilih",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        if (state.selectedIds.size == 1) {
                            val single = state.allItems.firstOrNull { it.id == state.selectedIds.first() }
                            if (single != null) {
                                IconButton(
                                    onClick = { onToggleFavorite(single) },
                                    modifier = Modifier.testTag("saved_favorite_selected")
                                ) {
                                    Icon(
                                        imageVector = if (single.isFavorite) Icons.Rounded.Star else Icons.Outlined.StarOutline,
                                        contentDescription = if (single.isFavorite) "Hapus dari favorit" else "Tambah ke favorit",
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                                if (single.mediaType != MediaType.AUDIO.name) {
                                    IconButton(
                                        onClick = { onSendToTools(single) },
                                        modifier = Modifier.testTag("saved_send_to_tools")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Outlined.Tune,
                                            contentDescription = "Kompres atau ubah format",
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer
                                        )
                                    }
                                }
                            }
                        }
                        IconButton(
                            onClick = onSelectAll,
                            modifier = Modifier.testTag("saved_select_all")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SelectAll,
                                contentDescription = stringResource(R.string.cd_select_all),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("saved_delete_selected")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.cd_delete),
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                    }
                }
            }

            if (state.allItems.isNotEmpty()) {
                val chips = listOf(
                    SavedFilter.ALL to "Semua",
                    SavedFilter.FAVORITE to "Favorit (${state.favoriteCount})",
                    SavedFilter.STUDIO to "Studio",
                    SavedFilter.WA_STATUS to "Status WA",
                    SavedFilter.SOCIAL to "Sosmed",
                    SavedFilter.COMPRESSED to "Kompres",
                    SavedFilter.CONVERTED to "Konversi",
                    SavedFilter.IMPORTED to "Impor",
                    SavedFilter.PHOTO to "Foto",
                    SavedFilter.VIDEO to "Video",
                    SavedFilter.AUDIO to "Audio"
                )
                if (adaptive.useCompactHeaderRow) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = adaptive.horizontalPadding, vertical = adaptive.verticalPadding),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${state.allItems.size} file",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = MediaStoreHelper.formatFileSize(state.totalSizeBytes),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            chips.forEach { (filter, label) ->
                                val selected = state.filter == filter
                                FilterChip(
                                    selected = selected,
                                    onClick = { onFilterChange(filter) },
                                    label = { Text(text = label, style = MaterialTheme.typography.labelMedium) },
                                    leadingIcon = if (selected) {
                                        {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    } else null,
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                        selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                    ),
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("saved_filter_${filter.name.lowercase()}")
                                )
                            }
                        }

                        IconButton(
                            onClick = {
                                if (showSearch && state.searchQuery.isNotEmpty()) {
                                    onSearchQueryChange("")
                                }
                                showSearch = !showSearch
                            },
                            modifier = Modifier.testTag("saved_search_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Cari media",
                                tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SortDropdownButton(
                            selectedOption = state.sortOption,
                            onSelect = onSortChange,
                            testTag = "saved_sort_button"
                        )
                    }
                } else {
                    Surface(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = adaptive.horizontalPadding, vertical = adaptive.verticalPadding),
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerLowest,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.FolderCopy,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "${state.allItems.size} file",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = MediaStoreHelper.formatFileSize(state.totalSizeBytes),
                                    style = MaterialTheme.typography.labelMedium.copy(fontFamily = JetBrainsMono),
                                    color = MaterialTheme.colorScheme.primary
                                )
                            }
                            IconButton(
                                onClick = {
                                    if (showSearch && state.searchQuery.isNotEmpty()) {
                                        onSearchQueryChange("")
                                    }
                                    showSearch = !showSearch
                                },
                                modifier = Modifier.testTag("saved_search_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Cari media",
                                    tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SortDropdownButton(
                                selectedOption = state.sortOption,
                                onSelect = onSortChange,
                                testTag = "saved_sort_button"
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = adaptive.horizontalPadding, vertical = 4.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        chips.forEach { (filter, label) ->
                            val selected = state.filter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { onFilterChange(filter) },
                                label = {
                                    Text(
                                        text = label,
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                leadingIcon = if (selected) {
                                    {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                } else null,
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedLeadingIconColor = MaterialTheme.colorScheme.onPrimaryContainer
                                ),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.testTag("saved_filter_${filter.name.lowercase()}")
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = showSearch) {
                    CompactSearchBar(
                        query = state.searchQuery,
                        placeholder = "Cari nama file tersimpan…",
                        onQueryChange = onSearchQueryChange,
                        onClose = {
                            onSearchQueryChange("")
                            showSearch = false
                        },
                        modifier = Modifier.padding(horizontal = adaptive.horizontalPadding, vertical = 4.dp),
                        testTag = "saved_search_input"
                    )
                }
                HorizontalDivider(
                    modifier = Modifier.padding(top = 4.dp),
                    thickness = 1.dp,
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                )
            }

            Spacer(modifier = Modifier.height(6.dp))

            when {
                state.allItems.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EmptyIllustrationState(
                            illustrationRes = R.drawable.img_empty_saved_1798633157237,
                            title = stringResource(R.string.saved_empty_title),
                            description = stringResource(R.string.saved_empty_desc),
                            primaryButtonText = "Lihat Status WA",
                            onPrimaryClick = onGoToStatusTab,
                            secondaryButtonText = stringResource(R.string.status_import_btn),
                            onSecondaryClick = onImportFromGallery,
                            primaryTestTag = "saved_empty_go_status_button"
                        )
                    }
                }

                state.filteredItems.isEmpty() -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Tidak ada media untuk filter ini.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                else -> {
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(
                            start = adaptive.horizontalPadding,
                            end = adaptive.horizontalPadding,
                            top = 6.dp,
                            bottom = 28.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                        verticalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("saved_grid")
                    ) {
                        items(items = state.filteredItems, key = { it.id }) { entity ->
                            val mediaType = runCatching {
                                MediaType.valueOf(entity.mediaType)
                            }.getOrDefault(MediaType.PHOTO)
                            val badge = when (entity.source) {
                                MediaSource.WHATSAPP_STATUS.name -> "WA"
                                MediaSource.WHATSAPP_BUSINESS_STATUS.name -> "WA Biz"
                                MediaSource.SOCIAL_DOWNLOAD.name -> "Sosmed"
                                MediaSource.COMPRESSED.name -> "Kompres"
                                MediaSource.CONVERTED.name -> "Konversi"
                                MediaSource.QUOTE_CREATED.name -> "Quote"
                                MediaSource.WATERMARKED.name -> "Watermark"
                                MediaSource.AUDIO_EXTRACTED.name -> "Audio"
                                MediaSource.QR_CREATED.name -> "QR"
                                MediaSource.STICKER_CREATED.name -> "Stiker"
                                MediaSource.BG_REMOVED.name -> "Hapus BG"
                                MediaSource.SCAN_CREATED.name -> "Scan"
                                else -> "Impor"
                            }
                            val isSelected = entity.id in state.selectedIds
                            MediaGridCard(
                                mediaUri = Uri.parse(entity.savedUri),
                                mediaType = mediaType,
                                sizeBytes = entity.sizeBytes,
                                badgeText = badge,
                                isSaved = true,
                                isFavorite = entity.isFavorite,
                                isSelected = isSelected,
                                isSelectionMode = state.isSelectionMode,
                                onClick = {
                                    if (state.isSelectionMode) onItemLongClick(entity)
                                    else onItemClick(entity)
                                },
                                onLongClick = { onItemLongClick(entity) },
                                testTag = "saved_card_${entity.id}"
                            )
                        }
                    }
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Hapus ${state.selectedIds.size} Media?") },
            text = {
                Text("Kamu bisa menghapus dari daftar aplikasi saja atau sekaligus menghapus file dari Galeri perangkat.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteSelected(true)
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
                    TextButton(onClick = { showDeleteConfirm = false }) {
                        Text("Batal")
                    }
                    TextButton(onClick = {
                        showDeleteConfirm = false
                        onDeleteSelected(false)
                    }) {
                        Text("Daftar Saja")
                    }
                }
            }
        )
    }
}
