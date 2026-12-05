package com.example.viewmodel

import android.app.Application
import android.content.Intent
import android.net.Uri
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.WallpaperApplier
import com.example.data.WallpaperRepository
import com.example.data.WallpaperStorageHelper
import com.example.data.local.ScreensaverPreferences
import com.example.data.local.WallpaperDatabase
import com.example.data.remote.NetworkModule
import com.example.model.SavedFilter
import com.example.model.ScreensaverConfig
import com.example.model.WallpaperApplyTarget
import com.example.model.WallpaperItem
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class AppDestination {
    EXPLORE,
    SAVED,
    SCREENSAVER
}

data class WallpaperUiState(
    val currentTab: AppDestination = AppDestination.EXPLORE,
    val exploreWallpapers: List<WallpaperItem> = emptyList(),
    val savedWallpapers: List<WallpaperItem> = emptyList(),
    val categories: List<String> = listOf("All"),
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val savedFilter: SavedFilter = SavedFilter.ALL,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isRefreshingSaved: Boolean = false,
    val isLoadingMore: Boolean = false,
    val canLoadMore: Boolean = true,
    val lastRefreshedLabel: String? = null,
    val errorMessage: String? = null,
    val selectedWallpaperId: String? = null,
    val busyWallpaperId: String? = null,
    val screensaverConfig: ScreensaverConfig = ScreensaverConfig(),
    val isLivePreviewActive: Boolean = false
) {
    val filteredExploreWallpapers: List<WallpaperItem>
        get() = exploreWallpapers.filter { item ->
            val matchesCat = selectedCategory == "All" ||
                item.category.equals(selectedCategory, ignoreCase = true)
            val query = searchQuery.trim()
            val matchesQuery = query.isBlank() ||
                item.title.contains(query, ignoreCase = true) ||
                item.category.contains(query, ignoreCase = true)
            matchesCat && matchesQuery
        }

    val filteredSavedWallpapers: List<WallpaperItem>
        get() = when (savedFilter) {
            SavedFilter.ALL -> savedWallpapers
            SavedFilter.FAVORITES -> savedWallpapers.filter { it.isFavorite }
            SavedFilter.SCREENSAVER -> savedWallpapers.filter { it.isScreensaverIncluded }
        }

    val screensaverPlaylist: List<WallpaperItem>
        get() = savedWallpapers.filter { it.isScreensaverIncluded }

    val totalSavedBytes: Long
        get() = savedWallpapers.sumOf { it.fileSizeBytes }

    val selectedWallpaper: WallpaperItem?
        get() {
            val id = selectedWallpaperId ?: return null
            return savedWallpapers.firstOrNull { it.id == id }
                ?: exploreWallpapers.firstOrNull { it.id == id }
        }
}

sealed interface UiEvent {
    data class ShowMessage(val message: String) : UiEvent
    data class LaunchIntent(val intent: Intent) : UiEvent
}

private data class InternalState(
    val currentTab: AppDestination = AppDestination.EXPLORE,
    val rawRemoteWallpapers: List<WallpaperItem> = emptyList(),
    val selectedCategory: String = "All",
    val searchQuery: String = "",
    val isSearchVisible: Boolean = false,
    val savedFilter: SavedFilter = SavedFilter.ALL,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isRefreshingSaved: Boolean = false,
    val isLoadingMore: Boolean = false,
    val currentPage: Int = 1,
    val canLoadMore: Boolean = true,
    val lastRefreshedLabel: String? = null,
    val errorMessage: String? = null,
    val selectedWallpaperId: String? = null,
    val busyWallpaperId: String? = null,
    val isLivePreviewActive: Boolean = false
)

class WallpaperViewModel(application: Application) : AndroidViewModel(application) {

    private val repository: WallpaperRepository
    private val internalState = MutableStateFlow(InternalState())

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 8)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val uiState: StateFlow<WallpaperUiState>

    init {
        val db = WallpaperDatabase.getInstance(application)
        val storageHelper = WallpaperStorageHelper(application)
        val applier = WallpaperApplier(application, storageHelper)
        val screensaverPrefs = ScreensaverPreferences(application)

        repository = WallpaperRepository(
            apiService = NetworkModule.apiService,
            savedDao = db.savedWallpaperDao(),
            storageHelper = storageHelper,
            wallpaperApplier = applier,
            screensaverPreferences = screensaverPrefs
        )

        uiState = combine(
            internalState,
            repository.savedWallpapersFlow,
            repository.screensaverConfigFlow
        ) { state, savedList, screensaverConfig ->
            val savedById = savedList.associateBy { it.id }
            val mergedRemote = state.rawRemoteWallpapers.map { remote ->
                val saved = savedById[remote.id]
                if (saved != null) {
                    remote.copy(
                        localFilePath = saved.localFilePath,
                        mediaStoreUri = saved.mediaStoreUri,
                        fileSizeBytes = saved.fileSizeBytes,
                        savedAt = saved.savedAt,
                        isSavedOffline = true,
                        isFavorite = saved.isFavorite,
                        isScreensaverIncluded = saved.isScreensaverIncluded
                    )
                } else {
                    remote
                }
            }

            val dynamicCategories = buildList {
                add("All")
                addAll(
                    mergedRemote.map { it.category }
                        .filter { it.isNotBlank() }
                        .distinct()
                        .sorted()
                )
            }

            WallpaperUiState(
                currentTab = state.currentTab,
                exploreWallpapers = mergedRemote,
                savedWallpapers = savedList,
                categories = dynamicCategories,
                selectedCategory = if (state.selectedCategory in dynamicCategories) {
                    state.selectedCategory
                } else {
                    "All"
                },
                searchQuery = state.searchQuery,
                isSearchVisible = state.isSearchVisible,
                savedFilter = state.savedFilter,
                isLoading = state.isLoading,
                isRefreshing = state.isRefreshing,
                isRefreshingSaved = state.isRefreshingSaved,
                isLoadingMore = state.isLoadingMore,
                canLoadMore = state.canLoadMore,
                lastRefreshedLabel = state.lastRefreshedLabel,
                errorMessage = state.errorMessage,
                selectedWallpaperId = state.selectedWallpaperId,
                busyWallpaperId = state.busyWallpaperId,
                screensaverConfig = screensaverConfig,
                isLivePreviewActive = state.isLivePreviewActive
            )
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000L),
            initialValue = WallpaperUiState(isLoading = true)
        )

        loadInitialWallpapers()
    }

    fun selectTab(tab: AppDestination) {
        internalState.update { it.copy(currentTab = tab) }
    }

    fun selectCategory(category: String) {
        internalState.update { it.copy(selectedCategory = category) }
    }

    fun selectSavedFilter(filter: SavedFilter) {
        internalState.update { it.copy(savedFilter = filter) }
    }

    fun toggleSearchVisibility() {
        internalState.update { state ->
            val nextVisible = !state.isSearchVisible
            state.copy(
                isSearchVisible = nextVisible,
                searchQuery = if (!nextVisible) "" else state.searchQuery
            )
        }
    }

    fun updateSearchQuery(query: String) {
        internalState.update { it.copy(searchQuery = query) }
    }

    fun submitRemoteSearch() {
        val query = internalState.value.searchQuery.trim()
        loadInitialWallpapers(query = query.takeIf { it.isNotBlank() })
    }

    fun openWallpaperDetail(item: WallpaperItem) {
        internalState.update { it.copy(selectedWallpaperId = item.id) }
    }

    fun closeWallpaperDetail() {
        internalState.update { it.copy(selectedWallpaperId = null) }
    }

    fun setLivePreviewActive(active: Boolean) {
        internalState.update { it.copy(isLivePreviewActive = active) }
    }

    fun loadInitialWallpapers(isPullRefresh: Boolean = false, query: String? = null) {
        viewModelScope.launch {
            internalState.update {
                it.copy(
                    isLoading = !isPullRefresh && it.rawRemoteWallpapers.isEmpty(),
                    isRefreshing = isPullRefresh,
                    errorMessage = null
                )
            }

            val result = repository.fetchRemoteWallpapers(page = 1, searchQuery = query)
            result.fold(
                onSuccess = { items ->
                    val timeLabel = java.text.SimpleDateFormat("HH:mm", java.util.Locale.getDefault())
                        .format(java.util.Date())
                    internalState.update {
                        it.copy(
                            rawRemoteWallpapers = items,
                            currentPage = 1,
                            canLoadMore = items.isNotEmpty(),
                            isLoading = false,
                            isRefreshing = false,
                            lastRefreshedLabel = timeLabel,
                            errorMessage = null
                        )
                    }
                },
                onFailure = { error ->
                    internalState.update {
                        it.copy(
                            isLoading = false,
                            isRefreshing = false,
                            errorMessage = error.localizedMessage
                                ?: "Unable to connect to https://cutepics.24x7.hk/"
                        )
                    }
                }
            )
        }
    }

    fun loadNextPage() {
        val current = internalState.value
        if (current.isLoadingMore || current.isLoading || !current.canLoadMore) return

        viewModelScope.launch {
            internalState.update { it.copy(isLoadingMore = true) }
            val nextPage = current.currentPage + 1
            val query = current.searchQuery.trim().takeIf { it.isNotBlank() }

            val result = repository.fetchRemoteWallpapers(page = nextPage, searchQuery = query)
            result.fold(
                onSuccess = { newItems ->
                    internalState.update { state ->
                        val existingIds = state.rawRemoteWallpapers.map { it.id }.toSet()
                        val uniqueAdded = newItems.filter { it.id !in existingIds }
                        state.copy(
                            rawRemoteWallpapers = state.rawRemoteWallpapers + uniqueAdded,
                            currentPage = nextPage,
                            canLoadMore = uniqueAdded.isNotEmpty(),
                            isLoadingMore = false
                        )
                    }
                },
                onFailure = {
                    internalState.update { it.copy(isLoadingMore = false, canLoadMore = false) }
                }
            )
        }
    }

    fun saveOffline(item: WallpaperItem) {
        viewModelScope.launch {
            internalState.update { it.copy(busyWallpaperId = item.id) }
            val result = repository.saveWallpaperOffline(item, includeInScreensaver = true)
            internalState.update { it.copy(busyWallpaperId = null) }
            result.fold(
                onSuccess = {
                    emitMessage(getApplication<Application>().getString(R.string.msg_saved_offline))
                },
                onFailure = { err ->
                    emitMessage(err.localizedMessage ?: "Failed to save image offline")
                }
            )
        }
    }

    fun removeOffline(item: WallpaperItem) {
        viewModelScope.launch {
            internalState.update { it.copy(busyWallpaperId = item.id) }
            val result = repository.removeOfflineWallpaper(item)
            internalState.update { state ->
                val stillInRemote = state.rawRemoteWallpapers.any { it.id == item.id }
                state.copy(
                    busyWallpaperId = null,
                    selectedWallpaperId = if (!stillInRemote && state.selectedWallpaperId == item.id) {
                        null
                    } else {
                        state.selectedWallpaperId
                    }
                )
            }
            result.fold(
                onSuccess = {
                    emitMessage(getApplication<Application>().getString(R.string.msg_removed_offline))
                },
                onFailure = { err ->
                    emitMessage(err.localizedMessage ?: "Failed to remove offline wallpaper")
                }
            )
        }
    }

    fun downloadToGallery(item: WallpaperItem) {
        viewModelScope.launch {
            internalState.update { it.copy(busyWallpaperId = item.id) }
            val result = repository.downloadToDeviceGallery(item)
            internalState.update { it.copy(busyWallpaperId = null) }
            result.fold(
                onSuccess = {
                    emitMessage(getApplication<Application>().getString(R.string.msg_downloaded_gallery))
                },
                onFailure = { err ->
                    emitMessage(err.localizedMessage ?: "Failed to download wallpaper")
                }
            )
        }
    }

    fun applyWallpaper(item: WallpaperItem, target: WallpaperApplyTarget) {
        viewModelScope.launch {
            internalState.update { it.copy(busyWallpaperId = item.id) }
            val result = repository.applyAsWallpaper(item, target)
            internalState.update { it.copy(busyWallpaperId = null) }
            result.fold(
                onSuccess = {
                    emitMessage(getApplication<Application>().getString(R.string.msg_wallpaper_applied))
                },
                onFailure = { err ->
                    emitMessage(err.localizedMessage ?: "Unable to set wallpaper")
                }
            )
        }
    }

    fun openSystemCropWallpaper(item: WallpaperItem) {
        viewModelScope.launch {
            internalState.update { it.copy(busyWallpaperId = item.id) }
            val result = repository.buildSystemCropIntent(item)
            internalState.update { it.copy(busyWallpaperId = null) }
            result.fold(
                onSuccess = { intent -> _events.tryEmit(UiEvent.LaunchIntent(intent)) },
                onFailure = { err -> emitMessage(err.localizedMessage ?: "Unable to open system cropper") }
            )
        }
    }

    fun shareWallpaper(item: WallpaperItem) {
        viewModelScope.launch {
            internalState.update { it.copy(busyWallpaperId = item.id) }
            val result = repository.getShareableUri(item)
            internalState.update { it.copy(busyWallpaperId = null) }
            result.fold(
                onSuccess = { uri ->
                    val shareIntent = Intent(Intent.ACTION_SEND).apply {
                        type = "image/*"
                        putExtra(Intent.EXTRA_STREAM, uri)
                        putExtra(Intent.EXTRA_TEXT, item.title)
                        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                    }
                    _events.tryEmit(
                        UiEvent.LaunchIntent(Intent.createChooser(shareIntent, item.title))
                    )
                },
                onFailure = { err ->
                    emitMessage(err.localizedMessage ?: "Unable to share image")
                }
            )
        }
    }

    fun toggleFavorite(item: WallpaperItem) {
        viewModelScope.launch {
            repository.toggleFavorite(item).onFailure { err ->
                emitMessage(err.localizedMessage ?: "Could not update favorite")
            }
        }
    }

    fun toggleScreensaverInclusion(item: WallpaperItem) {
        viewModelScope.launch {
            repository.toggleScreensaverInclusion(item).fold(
                onSuccess = { included ->
                    emitMessage(
                        if (included) "Added to Screensaver playlist"
                        else "Removed from Screensaver playlist"
                    )
                },
                onFailure = { err ->
                    emitMessage(err.localizedMessage ?: "Could not update screensaver playlist")
                }
            )
        }
    }

    fun importPhotoFromPicker(uri: Uri) {
        viewModelScope.launch {
            repository.importLocalPhoto(uri).fold(
                onSuccess = {
                    emitMessage(getApplication<Application>().getString(R.string.msg_imported_photo))
                },
                onFailure = { err ->
                    emitMessage(err.localizedMessage ?: "Failed to import selected photo")
                }
            )
        }
    }

    fun setScreensaverInterval(seconds: Int) {
        viewModelScope.launch {
            repository.updateScreensaverInterval(seconds)
        }
    }

    fun setScreensaverShowClock(show: Boolean) {
        viewModelScope.launch {
            repository.updateScreensaverShowClock(show)
        }
    }

    fun setScreensaverShuffle(shuffle: Boolean) {
        viewModelScope.launch {
            repository.updateScreensaverShuffle(shuffle)
        }
    }

    fun refreshSavedVault() {
        viewModelScope.launch {
            internalState.update { it.copy(isRefreshingSaved = true) }
            runCatching { repository.verifyOfflineVaultIntegrity() }
            kotlinx.coroutines.delay(300L)
            internalState.update { it.copy(isRefreshingSaved = false) }
            emitMessage(getApplication<Application>().getString(R.string.msg_vault_refreshed))
        }
    }

    fun clearGlideCache() {
        viewModelScope.launch {
            repository.clearImageCache()
            emitMessage(getApplication<Application>().getString(R.string.msg_cache_cleared))
        }
    }

    private fun emitMessage(message: String) {
        _events.tryEmit(UiEvent.ShowMessage(message))
    }
}
