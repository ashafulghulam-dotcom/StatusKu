package com.example.ui.screens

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
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Refresh
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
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
import com.example.data.model.MediaSortOption
import com.example.data.model.MediaType
import com.example.data.model.StatusFilter
import com.example.data.model.StatusItem
import com.example.data.model.WhatsAppVariant
import com.example.ui.components.CompactSearchBar
import com.example.ui.components.EmptyIllustrationState
import com.example.ui.components.MediaGridCard
import com.example.ui.components.SortDropdownButton
import com.example.ui.components.computeAdaptiveSpec
import com.example.ui.components.rememberIsTelevision
import com.example.ui.viewmodel.StatusUiState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StatusScreen(
    state: StatusUiState,
    onSelectVariant: (WhatsAppVariant) -> Unit,
    onRequestFolderAccess: (WhatsAppVariant) -> Unit,
    onImportFromGallery: () -> Unit,
    onRefresh: () -> Unit,
    onFilterChange: (StatusFilter) -> Unit,
    onSortChange: (MediaSortOption) -> Unit,
    onSearchQueryChange: (String) -> Unit,
    onSaveAllUnsaved: () -> Unit,
    onItemClick: (StatusItem) -> Unit,
    onItemLongClick: (StatusItem) -> Unit,
    onQuickSave: (StatusItem) -> Unit,
    onSelectAll: () -> Unit,
    onClearSelection: () -> Unit,
    onSaveSelected: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showSearch by remember { mutableStateOf(state.searchQuery.isNotEmpty()) }
    val isTv = rememberIsTelevision()
    BoxWithConstraints(modifier = modifier.fillMaxSize()) {
        val adaptive = computeAdaptiveSpec(maxWidth, maxHeight, isTv)
        val columns = adaptive.gridColumns

        Column(modifier = Modifier.fillMaxSize()) {
            // Selection action bar or compact controls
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
                            modifier = Modifier.testTag("status_clear_selection")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = stringResource(R.string.cd_close),
                                tint = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                        }
                        Text(
                            text = "${state.selectedKeys.size} dipilih",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(
                            onClick = onSelectAll,
                            modifier = Modifier.testTag("status_select_all")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.SelectAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Semua")
                        }
                    }
                }
            }

            // WhatsApp Variant Selector + Filter Chips (single row on tablet landscape/laptop/TV)
            val photoCount = state.items.count { it.mediaType == MediaType.PHOTO }
            val videoCount = state.items.count { it.mediaType == MediaType.VIDEO }

            if (adaptive.useCompactHeaderRow) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = adaptive.horizontalPadding, vertical = adaptive.verticalPadding),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .width(280.dp)
                            .testTag("wa_variant_selector")
                    ) {
                        WhatsAppVariant.entries.forEachIndexed { index, variant ->
                            SegmentedButton(
                                selected = state.activeVariant == variant,
                                onClick = { onSelectVariant(variant) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = WhatsAppVariant.entries.size
                                ),
                                label = {
                                    Text(
                                        text = variant.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            )
                        }
                    }

                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatusChipItem(
                            label = "Semua (${state.items.size})",
                            selected = state.filter == StatusFilter.ALL,
                            onClick = { onFilterChange(StatusFilter.ALL) },
                            testTag = "filter_status_all"
                        )
                        StatusChipItem(
                            label = "Baru (${state.unsavedCount})",
                            selected = state.filter == StatusFilter.UNSAVED,
                            onClick = { onFilterChange(StatusFilter.UNSAVED) },
                            testTag = "filter_status_unsaved"
                        )
                        StatusChipItem(
                            label = "Tersimpan (${state.savedCount})",
                            selected = state.filter == StatusFilter.SAVED,
                            onClick = { onFilterChange(StatusFilter.SAVED) },
                            testTag = "filter_status_saved"
                        )
                        StatusChipItem(
                            label = "Foto ($photoCount)",
                            selected = state.filter == StatusFilter.PHOTO,
                            onClick = { onFilterChange(StatusFilter.PHOTO) },
                            testTag = "filter_status_photo"
                        )
                        StatusChipItem(
                            label = "Video ($videoCount)",
                            selected = state.filter == StatusFilter.VIDEO,
                            onClick = { onFilterChange(StatusFilter.VIDEO) },
                            testTag = "filter_status_video"
                        )
                    }

                    if (state.hasPermission) {
                        IconButton(
                            onClick = {
                                if (showSearch && state.searchQuery.isNotEmpty()) {
                                    onSearchQueryChange("")
                                }
                                showSearch = !showSearch
                            },
                            modifier = Modifier.testTag("status_search_toggle")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Search,
                                contentDescription = "Cari status",
                                tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        SortDropdownButton(
                            selectedOption = state.sortOption,
                            onSelect = onSortChange,
                            testTag = "status_sort_button"
                        )
                        IconButton(
                            onClick = onRefresh,
                            modifier = Modifier.testTag("status_refresh_button")
                        ) {
                            Icon(
                                imageVector = Icons.Outlined.Refresh,
                                contentDescription = stringResource(R.string.cd_refresh),
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = adaptive.horizontalPadding, vertical = adaptive.verticalPadding)
                ) {
                    SingleChoiceSegmentedButtonRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("wa_variant_selector")
                    ) {
                        WhatsAppVariant.entries.forEachIndexed { index, variant ->
                            SegmentedButton(
                                selected = state.activeVariant == variant,
                                onClick = { onSelectVariant(variant) },
                                shape = SegmentedButtonDefaults.itemShape(
                                    index = index,
                                    count = WhatsAppVariant.entries.size
                                ),
                                label = {
                                    Text(
                                        text = variant.label,
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(8.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusChipItem(
                                label = "Semua (${state.items.size})",
                                selected = state.filter == StatusFilter.ALL,
                                onClick = { onFilterChange(StatusFilter.ALL) },
                                testTag = "filter_status_all"
                            )
                            StatusChipItem(
                                label = "Baru (${state.unsavedCount})",
                                selected = state.filter == StatusFilter.UNSAVED,
                                onClick = { onFilterChange(StatusFilter.UNSAVED) },
                                testTag = "filter_status_unsaved"
                            )
                            StatusChipItem(
                                label = "Tersimpan (${state.savedCount})",
                                selected = state.filter == StatusFilter.SAVED,
                                onClick = { onFilterChange(StatusFilter.SAVED) },
                                testTag = "filter_status_saved"
                            )
                            StatusChipItem(
                                label = "Foto ($photoCount)",
                                selected = state.filter == StatusFilter.PHOTO,
                                onClick = { onFilterChange(StatusFilter.PHOTO) },
                                testTag = "filter_status_photo"
                            )
                            StatusChipItem(
                                label = "Video ($videoCount)",
                                selected = state.filter == StatusFilter.VIDEO,
                                onClick = { onFilterChange(StatusFilter.VIDEO) },
                                testTag = "filter_status_video"
                            )
                        }

                        if (state.hasPermission) {
                            IconButton(
                                onClick = {
                                    if (showSearch && state.searchQuery.isNotEmpty()) {
                                        onSearchQueryChange("")
                                    }
                                    showSearch = !showSearch
                                },
                                modifier = Modifier.testTag("status_search_toggle")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Search,
                                    contentDescription = "Cari status",
                                    tint = if (showSearch) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            SortDropdownButton(
                                selectedOption = state.sortOption,
                                onSelect = onSortChange,
                                testTag = "status_sort_button"
                            )
                            IconButton(
                                onClick = onRefresh,
                                modifier = Modifier.testTag("status_refresh_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Refresh,
                                    contentDescription = stringResource(R.string.cd_refresh),
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }

            HorizontalDivider(
                thickness = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
            )

            AnimatedVisibility(visible = showSearch && state.hasPermission) {
                CompactSearchBar(
                    query = state.searchQuery,
                    placeholder = "Cari nama file status…",
                    onQueryChange = onSearchQueryChange,
                    onClose = {
                        onSearchQueryChange("")
                        showSearch = false
                    },
                    modifier = Modifier.padding(horizontal = adaptive.horizontalPadding, vertical = 6.dp),
                    testTag = "status_search_input"
                )
            }

            AnimatedVisibility(
                visible = state.hasPermission && state.unsavedCount > 0 && !state.isSelectionMode && !state.isLoading
            ) {
                Surface(
                    shape = RoundedCornerShape(16.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLowest,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.28f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = adaptive.horizontalPadding, vertical = 8.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 8.dp, top = 8.dp, bottom = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Outlined.Download,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = "${state.unsavedCount} status belum disimpan",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        FilledTonalButton(
                            onClick = onSaveAllUnsaved,
                            enabled = !state.isSavingBatch,
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier.testTag("status_save_all_new")
                        ) {
                            Text(
                                text = if (state.isSavingBatch) "Menyimpan…" else "Simpan Semua",
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Bold)
                            )
                        }
                    }
                }
            }

            when {
                !state.hasPermission -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EmptyIllustrationState(
                            illustrationRes = R.drawable.img_empty_status_1798633157496,
                            title = stringResource(R.string.status_connect_title),
                            description = stringResource(R.string.status_connect_desc),
                            primaryButtonText = "Izinkan Folder ${state.activeVariant.label}",
                            onPrimaryClick = { onRequestFolderAccess(state.activeVariant) },
                            secondaryButtonText = stringResource(R.string.status_import_btn),
                            onSecondaryClick = onImportFromGallery,
                            primaryTestTag = "grant_status_folder_button"
                        )

                        // Trust badge card explaining ad-free & SAF privacy
                        Surface(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 4.dp),
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLowest,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(36.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = Icons.Rounded.VerifiedUser,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = "Tanpa iklan & tanpa izin galeri penuh. Pilih folder Android/media/.../.Statuses sekali saja.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(24.dp))
                    }
                }

                state.isLoading -> {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.height(12.dp))
                            Text(
                                text = "Membaca status terbaru…",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }

                state.filteredItems.isEmpty() -> {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState()),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        EmptyIllustrationState(
                            illustrationRes = R.drawable.img_empty_status_1798633157496,
                            title = stringResource(R.string.status_empty_title),
                            description = stringResource(R.string.status_empty_desc),
                            primaryButtonText = "Muat Ulang Status",
                            onPrimaryClick = onRefresh,
                            secondaryButtonText = "Ganti Folder Status",
                            onSecondaryClick = { onRequestFolderAccess(state.activeVariant) },
                            primaryTestTag = "empty_refresh_status_button"
                        )
                    }
                }

                else -> {
                    PullToRefreshBox(
                        isRefreshing = state.isLoading,
                        onRefresh = onRefresh,
                        modifier = Modifier.fillMaxSize()
                    ) {
                        LazyVerticalGrid(
                            columns = GridCells.Fixed(columns),
                            contentPadding = PaddingValues(
                                start = adaptive.horizontalPadding,
                                end = adaptive.horizontalPadding,
                                top = 8.dp,
                                bottom = if (state.isSelectionMode) 96.dp else 28.dp
                            ),
                            horizontalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                            verticalArrangement = Arrangement.spacedBy(adaptive.gridSpacing),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("status_grid")
                        ) {
                            items(
                                items = state.filteredItems,
                                key = { it.uri.toString() }
                            ) { item ->
                                val isSelected = item.uri.toString() in state.selectedKeys
                                MediaGridCard(
                                    mediaUri = item.uri,
                                    mediaType = item.mediaType,
                                    sizeBytes = item.sizeBytes,
                                    badgeText = if (item.mediaType == MediaType.VIDEO) "VIDEO" else null,
                                    isSaved = item.isSaved,
                                    isSelected = isSelected,
                                    isSelectionMode = state.isSelectionMode,
                                    onClick = {
                                        if (state.isSelectionMode) onItemLongClick(item)
                                        else onItemClick(item)
                                    },
                                    onLongClick = { onItemLongClick(item) },
                                    onQuickSave = { onQuickSave(item) },
                                    testTag = "status_card_${item.fileName}"
                                )
                            }
                        }

                        // Secondary subtle FAB to import photo/video or batch save
                        if (state.isSelectionMode) {
                            ExtendedFloatingActionButton(
                                onClick = onSaveSelected,
                                icon = {
                                    if (state.isSavingBatch) {
                                        CircularProgressIndicator(
                                            modifier = Modifier.size(20.dp),
                                            strokeWidth = 2.dp,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    } else {
                                        Icon(
                                            imageVector = Icons.Outlined.Download,
                                            contentDescription = null
                                        )
                                    }
                                },
                                text = {
                                    Text(
                                        text = "Simpan ${state.selectedKeys.size} Status",
                                        fontWeight = FontWeight.SemiBold
                                    )
                                },
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier
                                    .align(Alignment.BottomEnd)
                                    .padding(16.dp)
                                    .testTag("save_selected_fab")
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StatusChipItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String
) {
    FilterChip(
        selected = selected,
        onClick = onClick,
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
        modifier = Modifier.testTag(testTag)
    )
}
