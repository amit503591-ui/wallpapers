package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.outlined.CloudDone
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Slideshow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.model.ThemeMode
import com.example.model.WallpaperApplyTarget
import com.example.model.WallpaperItem
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.FullScreenScreensaverPreview
import com.example.ui.screens.SavedOfflineScreen
import com.example.ui.screens.ScreensaverScreen
import com.example.ui.screens.WallpaperDetailOverlay
import com.example.ui.theme.CutePicsWallsTheme
import com.example.viewmodel.AppDestination
import com.example.viewmodel.UiEvent
import com.example.viewmodel.WallpaperViewModel
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            CutePicsWallsApp()
        }
    }
}

@Composable
fun CutePicsWallsApp(
    viewModel: WallpaperViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val systemInDark = isSystemInDarkTheme()
    val isDarkTheme = when (uiState.themeMode) {
        ThemeMode.DARK -> true
        ThemeMode.LIGHT -> false
        ThemeMode.SYSTEM -> systemInDark
    }

    CutePicsWallsTheme(darkTheme = isDarkTheme) {
        CutePicsWallsScaffold(
            viewModel = viewModel,
            uiState = uiState,
            isDarkTheme = isDarkTheme
        )
    }
}

@Composable
private fun CutePicsWallsScaffold(
    viewModel: WallpaperViewModel,
    uiState: com.example.viewmodel.WallpaperUiState,
    isDarkTheme: Boolean
) {
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()

    // Zero-permission Android Photo Picker launcher (Google Play Policy compliant)
    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        uri?.let { viewModel.importPhotoFromPicker(it) }
    }

    // Zero-permission SAF JSON Favorites Backup & Restore launchers
    val backupJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/json")
    ) { uri ->
        uri?.let { viewModel.exportFavoritesBackup(it) }
    }

    val restoreJsonLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importFavoritesBackup(it) }
    }

    // Legacy Android 9 (API <= 28) write permission only; Android 10+ uses zero-permission MediaStore
    var pendingLegacyDownload by remember { mutableStateOf<WallpaperItem?>(null) }
    val legacyWritePermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        val pending = pendingLegacyDownload
        pendingLegacyDownload = null
        if (granted && pending != null) {
            viewModel.downloadToGallery(pending)
        } else if (!granted) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar("Storage permission is needed on Android 9 to export to Gallery")
            }
        }
    }

    fun requestGalleryDownload(item: WallpaperItem) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            viewModel.downloadToGallery(item)
        } else {
            val hasPerm = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED
            if (hasPerm) {
                viewModel.downloadToGallery(item)
            } else {
                pendingLegacyDownload = item
                legacyWritePermissionLauncher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
            }
        }
    }

    fun openSystemScreensaverSettings() {
        val intents = listOf(
            Intent(Settings.ACTION_DREAM_SETTINGS),
            Intent(Settings.ACTION_DISPLAY_SETTINGS)
        )
        var launched = false
        for (intent in intents) {
            val resolved = intent.resolveActivity(context.packageManager)
            if (resolved != null) {
                runCatching {
                    context.startActivity(intent)
                    launched = true
                }
                if (launched) break
            }
        }
        if (!launched) {
            coroutineScope.launch {
                snackbarHostState.showSnackbar(
                    context.getString(R.string.msg_dream_settings_unavailable)
                )
            }
        }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { event ->
            when (event) {
                is UiEvent.ShowMessage -> snackbarHostState.showSnackbar(event.message)
                is UiEvent.LaunchIntent -> {
                    runCatching { context.startActivity(event.intent) }
                        .onFailure {
                            snackbarHostState.showSnackbar("No compatible system app found")
                        }
                }
            }
        }
    }

    val navItems = listOf(
        Triple(AppDestination.EXPLORE, R.string.nav_explore, Icons.Filled.Explore to Icons.Outlined.Explore),
        Triple(AppDestination.SAVED, R.string.nav_saved, Icons.Filled.CloudDone to Icons.Outlined.CloudDone),
        Triple(AppDestination.SCREENSAVER, R.string.nav_screensaver, Icons.Filled.Slideshow to Icons.Outlined.Slideshow)
    )

    Box(modifier = Modifier.fillMaxSize()) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavigationRail = maxWidth >= 600.dp

            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                containerColor = MaterialTheme.colorScheme.background,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                bottomBar = {
                    if (!useNavigationRail) {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            navItems.forEach { (destination, labelRes, icons) ->
                                val selected = uiState.currentTab == destination
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = stringResource(labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(labelRes)) },
                                    modifier = Modifier.testTag("nav_${destination.name.lowercase()}")
                                )
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (useNavigationRail) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            navItems.forEach { (destination, labelRes, icons) ->
                                val selected = uiState.currentTab == destination
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectTab(destination) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) icons.first else icons.second,
                                            contentDescription = stringResource(labelRes)
                                        )
                                    },
                                    label = { Text(stringResource(labelRes)) },
                                    modifier = Modifier.testTag("rail_${destination.name.lowercase()}")
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f)) {
                        when (uiState.currentTab) {
                            AppDestination.EXPLORE -> ExploreScreen(
                                uiState = uiState,
                                isDarkTheme = isDarkTheme,
                                onToggleDayNight = { viewModel.toggleDayNightMode(isDarkTheme) },
                                onLaunchSlideshow = { viewModel.setLivePreviewActive(true) },
                                onWallpaperClick = viewModel::openWallpaperDetail,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onCategorySelected = viewModel::selectCategory,
                                onToggleSearch = viewModel::toggleSearchVisibility,
                                onSearchQueryChange = viewModel::updateSearchQuery,
                                onSearchSubmit = viewModel::submitRemoteSearch,
                                onRefresh = { viewModel.loadInitialWallpapers(isPullRefresh = true) },
                                onLoadMore = viewModel::loadNextPage,
                                onOpenOfflineVault = { viewModel.selectTab(AppDestination.SAVED) }
                            )

                            AppDestination.SAVED -> SavedOfflineScreen(
                                uiState = uiState,
                                isDarkTheme = isDarkTheme,
                                onToggleDayNight = { viewModel.toggleDayNightMode(isDarkTheme) },
                                onWallpaperClick = viewModel::openWallpaperDetail,
                                onToggleFavorite = viewModel::toggleFavorite,
                                onFilterSelected = viewModel::selectSavedFilter,
                                onImportFromPhotoPicker = {
                                    photoPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                onBackupFavoritesJson = {
                                    backupJsonLauncher.launch("cutepics_favorites_backup.json")
                                },
                                onRestoreFavoritesJson = {
                                    restoreJsonLauncher.launch(arrayOf("application/json", "text/plain"))
                                },
                                onRefreshVault = viewModel::refreshSavedVault
                            )

                            AppDestination.SCREENSAVER -> ScreensaverScreen(
                                uiState = uiState,
                                isDarkTheme = isDarkTheme,
                                onToggleDayNight = { viewModel.toggleDayNightMode(isDarkTheme) },
                                onThemeModeSelected = viewModel::setThemeMode,
                                onOpenSystemDreamSettings = ::openSystemScreensaverSettings,
                                onLaunchLivePreview = { viewModel.setLivePreviewActive(true) },
                                onIntervalSelected = viewModel::setScreensaverInterval,
                                onToggleShowClock = viewModel::setScreensaverShowClock,
                                onToggleShuffle = viewModel::setScreensaverShuffle,
                                onToggleWallpaperInScreensaver = viewModel::toggleScreensaverInclusion,
                                onPreCacheAlbum = viewModel::preCacheCurrentAlbum,
                                onStorageQuotaSelected = viewModel::setStorageQuotaMb,
                                onImageQualitySelected = viewModel::setImageQuality,
                                onClearGlideCache = viewModel::clearGlideCache,
                                onRefreshPlaylist = viewModel::refreshSavedVault
                            )
                        }
                    }
                }
            }
        }

        // Full-Screen Android Wallpaper Studio Overlay
        val selectedWallpaper = uiState.selectedWallpaper
        AnimatedVisibility(
            visible = selectedWallpaper != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            if (selectedWallpaper != null) {
                WallpaperDetailOverlay(
                    item = selectedWallpaper,
                    isBusy = uiState.busyWallpaperId == selectedWallpaper.id,
                    extractedPalette = uiState.extractedPalette,
                    isExtractingPalette = uiState.isExtractingPalette,
                    onDismiss = viewModel::closeWallpaperDetail,
                    onSaveOffline = { viewModel.saveOffline(selectedWallpaper) },
                    onRemoveOffline = { viewModel.removeOffline(selectedWallpaper) },
                    onDownloadGallery = { requestGalleryDownload(selectedWallpaper) },
                    onApplyWallpaper = { target, filter, dualScreenBlur ->
                        viewModel.applyWallpaper(
                            item = selectedWallpaper,
                            target = target,
                            filter = filter,
                            dualScreenIconBlur = dualScreenBlur
                        )
                    },
                    onSystemCropWallpaper = { viewModel.openSystemCropWallpaper(selectedWallpaper) },
                    onToggleScreensaver = { viewModel.toggleScreensaverInclusion(selectedWallpaper) },
                    onOpenDreamSettings = ::openSystemScreensaverSettings,
                    onToggleFavorite = { viewModel.toggleFavorite(selectedWallpaper) },
                    onNativeShareFile = { viewModel.shareWallpaper(selectedWallpaper) },
                    onSocialShare = { platform -> viewModel.shareWallpaperToSocial(selectedWallpaper, platform) },
                    onNotifyMessage = viewModel::notifyMessage
                )
            }
        }

        // Ambient Fullscreen Slideshow Mode Overlay
        AnimatedVisibility(
            visible = uiState.isLivePreviewActive,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            val slideshowItems = uiState.screensaverPlaylist.ifEmpty {
                uiState.filteredExploreWallpapers.ifEmpty { uiState.savedWallpapers }
            }
            FullScreenScreensaverPreview(
                playlist = slideshowItems,
                config = uiState.screensaverConfig,
                speedSeconds = uiState.studioSettings.slideshowSpeedSeconds,
                onSpeedSelected = viewModel::setSlideshowSpeed,
                onSetCurrentWallpaper = { activeSlide ->
                    viewModel.applyWallpaper(activeSlide, WallpaperApplyTarget.BOTH)
                },
                onDismiss = { viewModel.setLivePreviewActive(false) }
            )
        }
    }
}
