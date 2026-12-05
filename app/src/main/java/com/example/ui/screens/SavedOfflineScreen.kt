package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.staggeredgrid.LazyVerticalStaggeredGrid
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridCells
import androidx.compose.foundation.lazy.staggeredgrid.StaggeredGridItemSpan
import androidx.compose.foundation.lazy.staggeredgrid.items
import androidx.compose.foundation.lazy.staggeredgrid.rememberLazyStaggeredGridState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.SavedFilter
import com.example.model.WallpaperItem
import com.example.ui.components.AppGalleryFooter
import com.example.ui.components.AppSectionHeader
import com.example.ui.components.WallpaperMasonryCard
import com.example.viewmodel.WallpaperUiState
import kotlinx.coroutines.launch
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SavedOfflineScreen(
    uiState: WallpaperUiState,
    onWallpaperClick: (WallpaperItem) -> Unit,
    onToggleFavorite: (WallpaperItem) -> Unit,
    onFilterSelected: (SavedFilter) -> Unit,
    onImportFromPhotoPicker: () -> Unit,
    onRefreshVault: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gridState = rememberLazyStaggeredGridState()
    val coroutineScope = rememberCoroutineScope()

    Column(modifier = modifier.fillMaxSize()) {
        // Branded Section Header with zero-permission Photo Picker import
        AppSectionHeader(
            title = stringResource(R.string.saved_title),
            subtitle = stringResource(R.string.saved_subtitle),
            actions = {
                FilledTonalButton(
                    onClick = onImportFromPhotoPicker,
                    shape = RoundedCornerShape(50),
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .testTag("import_photo_picker_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.AddPhotoAlternate,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.size(6.dp))
                    Text(stringResource(R.string.import_photo_action))
                }
            }
        )

        // Offline Storage Metrics Banner
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surfaceContainer,
            tonalElevation = 2.dp
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                VaultStatItem(
                    icon = Icons.Filled.CloudDone,
                    value = "${uiState.savedWallpapers.size}",
                    label = "Offline"
                )
                VaultStatItem(
                    icon = Icons.Filled.Slideshow,
                    value = "${uiState.screensaverPlaylist.size}",
                    label = "Screensaver"
                )
                VaultStatItem(
                    icon = Icons.Filled.FolderZip,
                    value = formatStorageSize(uiState.totalSavedBytes),
                    label = "Device Vault"
                )
            }
        }

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val filters = listOf(
                SavedFilter.ALL to R.string.filter_all_saved,
                SavedFilter.FAVORITES to R.string.filter_favorites,
                SavedFilter.SCREENSAVER to R.string.filter_screensaver
            )
            items(filters, key = { it.first.name }) { (filter, labelRes) ->
                FilterChip(
                    selected = uiState.savedFilter == filter,
                    onClick = { onFilterSelected(filter) },
                    label = { Text(stringResource(labelRes)) },
                    shape = RoundedCornerShape(50),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.testTag("saved_filter_${filter.name.lowercase()}")
                )
            }
        }

        // Pull-to-Refresh Offline Vault Area
        PullToRefreshBox(
            isRefreshing = uiState.isRefreshingSaved,
            onRefresh = onRefreshVault,
            modifier = Modifier
                .fillMaxSize()
                .testTag("saved_pull_to_refresh")
        ) {
            val items = uiState.filteredSavedWallpapers
            if (items.isEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 20.dp, vertical = 16.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    Column(
                        modifier = Modifier.widthIn(max = 420.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Image(
                            painter = painterResource(id = R.drawable.img_empty_gallery_1796479324383),
                            contentDescription = stringResource(R.string.cd_empty_illustration),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(175.dp)
                                .clip(RoundedCornerShape(24.dp))
                        )
                        Text(
                            text = stringResource(R.string.empty_saved_title),
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = stringResource(R.string.empty_saved_body),
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Button(
                            onClick = onImportFromPhotoPicker,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier.testTag("empty_import_photo_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AddPhotoAlternate,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.size(8.dp))
                            Text(stringResource(R.string.import_photo_action))
                        }
                    }

                    AppGalleryFooter(
                        itemSummary = "Pull down anytime to verify offline vault files",
                        onRefresh = onRefreshVault,
                        modifier = Modifier.widthIn(max = 520.dp)
                    )
                }
            } else {
                BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                    val columns = when {
                        maxWidth >= 900.dp -> 4
                        maxWidth >= 600.dp -> 3
                        else -> 2
                    }
                    LazyVerticalStaggeredGrid(
                        state = gridState,
                        columns = StaggeredGridCells.Fixed(columns),
                        contentPadding = PaddingValues(
                            start = 16.dp,
                            end = 16.dp,
                            top = 8.dp,
                            bottom = 20.dp
                        ),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalItemSpacing = 12.dp,
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("saved_masonry_grid")
                    ) {
                        items(items, key = { it.id }) { wallpaper ->
                            WallpaperMasonryCard(
                                item = wallpaper,
                                onClick = { onWallpaperClick(wallpaper) },
                                onToggleFavorite = { onToggleFavorite(wallpaper) }
                            )
                        }

                        item(span = StaggeredGridItemSpan.FullLine) {
                            AppGalleryFooter(
                                itemSummary = "${items.size} offline wallpapers • ${formatStorageSize(uiState.totalSavedBytes)} stored locally",
                                onRefresh = onRefreshVault,
                                onScrollToTop = {
                                    coroutineScope.launch {
                                        gridState.animateScrollToItem(0)
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun VaultStatItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    value: String,
    label: String
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Column {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun formatStorageSize(bytes: Long): String {
    if (bytes <= 0L) return "0 MB"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb < 0.1) {
        String.format(Locale.US, "%d KB", (bytes / 1024L).coerceAtLeast(1L))
    } else {
        String.format(Locale.US, "%.1f MB", mb)
    }
}
