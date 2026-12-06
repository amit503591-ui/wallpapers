package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.BlurOn
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Fullscreen
import androidx.compose.material.icons.filled.GridOn
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhonelinkSetup
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bumptech.glide.Glide
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.R
import com.example.data.WallpaperFilterProcessor
import com.example.model.DevicePreset
import com.example.model.MaterialYouPalette
import com.example.model.SimulatorScreenMode
import com.example.model.WallpaperApplyTarget
import com.example.model.WallpaperFilter
import com.example.model.WallpaperItem
import com.example.ui.components.PhoneSimulatorPreview

private enum class StudioTab(val label: String, val icon: ImageVector) {
    SIMULATOR("Device", Icons.Filled.PhoneAndroid),
    PALETTE("Material You", Icons.Filled.Palette),
    FILTERS("Filters & Blur", Icons.Filled.AutoAwesome)
}

@OptIn(ExperimentalGlideComposeApi::class, ExperimentalMaterial3Api::class)
@Composable
fun WallpaperDetailOverlay(
    item: WallpaperItem,
    isBusy: Boolean,
    extractedPalette: MaterialYouPalette,
    isExtractingPalette: Boolean,
    onDismiss: () -> Unit,
    onSaveOffline: () -> Unit,
    onRemoveOffline: () -> Unit,
    onDownloadGallery: () -> Unit,
    onApplyWallpaper: (WallpaperApplyTarget, WallpaperFilter, Boolean) -> Unit,
    onSystemCropWallpaper: () -> Unit,
    onToggleScreensaver: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onToggleFavorite: () -> Unit,
    onNativeShareFile: () -> Unit,
    onSocialShare: (String) -> Unit,
    onNotifyMessage: (String) -> Unit
) {
    BackHandler(onBack = onDismiss)

    val clipboardManager = LocalClipboardManager.current
    var isStudioMode by remember(item.id) { mutableStateOf(true) }
    var activeTab by remember { mutableStateOf(StudioTab.SIMULATOR) }
    var selectedPreset by remember { mutableStateOf(DevicePreset.GOOGLE_PIXEL) }
    var screenMode by remember { mutableStateOf(SimulatorScreenMode.LOCK) }
    var showSafeZones by remember { mutableStateOf(false) }
    var selectedFilter by remember(item.id) { mutableStateOf(WallpaperFilter.NORMAL) }
    var dualScreenIconBlur by remember(item.id) { mutableStateOf(false) }

    var showFullHud by remember { mutableStateOf(true) }
    var showApplySheet by remember { mutableStateOf(false) }
    var showShareSheet by remember { mutableStateOf(false) }

    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF050508))
    ) {
        if (!isStudioMode) {
            // Full-bleed Pinch-to-Zoom Preview with live filter
            val context = LocalContext.current
            val colorFilter = remember(selectedFilter) {
                WallpaperFilterProcessor.composeColorFilter(selectedFilter)
            }
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(item.id) {
                        detectTapGestures(
                            onTap = { showFullHud = !showFullHud },
                            onDoubleTap = {
                                if (scale > 1.05f) {
                                    scale = 1f
                                    offset = Offset.Zero
                                } else {
                                    scale = 2.2f
                                }
                            }
                        )
                    }
                    .pointerInput(item.id) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            val nextScale = (scale * zoom).coerceIn(1f, 3.5f)
                            scale = nextScale
                            offset = if (nextScale <= 1.02f) Offset.Zero else offset + pan
                        }
                    }
            ) {
                GlideImage(
                    model = item.preferredGlideModel(),
                    contentDescription = item.title,
                    contentScale = ContentScale.Fit,
                    colorFilter = colorFilter,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = scale
                            scaleY = scale
                            translationX = offset.x
                            translationY = offset.y
                        }
                ) { request ->
                    val cachedThumb = Glide.with(context)
                        .load(item.preferredThumbnailModel())
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .onlyRetrieveFromCache(true)
                    request
                        .thumbnail(cachedThumb)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .format(DecodeFormat.PREFER_ARGB_8888)
                }
            }
        }

        // Studio Layout (when isStudioMode == true) or Floating HUD (when Full View)
        Column(
            modifier = Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .navigationBarsPadding()
        ) {
            // Top Bar
            AnimatedVisibility(
                visible = isStudioMode || showFullHud,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                StudioTopBar(
                    item = item,
                    isStudioMode = isStudioMode,
                    onDismiss = onDismiss,
                    onToggleStudioMode = { isStudioMode = !isStudioMode },
                    onToggleFavorite = onToggleFavorite,
                    onOpenShare = { showShareSheet = true }
                )
            }

            // Center Stage: Live Android Phone Simulator
            if (isStudioMode) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    contentAlignment = Alignment.Center
                ) {
                    PhoneSimulatorPreview(
                        item = item,
                        devicePreset = selectedPreset,
                        screenMode = screenMode,
                        showSafeZones = showSafeZones,
                        filter = selectedFilter,
                        dualScreenIconBlur = dualScreenIconBlur,
                        palette = extractedPalette,
                        modifier = Modifier.fillMaxHeight()
                    )
                }

                // Studio Controls Deck (Simulator / Material You / Filters & Blur)
                StudioControlsDeck(
                    activeTab = activeTab,
                    onSelectTab = { activeTab = it },
                    selectedPreset = selectedPreset,
                    onSelectPreset = { selectedPreset = it },
                    screenMode = screenMode,
                    onSelectScreenMode = { screenMode = it },
                    showSafeZones = showSafeZones,
                    onToggleSafeZones = { showSafeZones = it },
                    palette = extractedPalette,
                    isExtractingPalette = isExtractingPalette,
                    onCopyHex = { hex ->
                        clipboardManager.setText(AnnotatedString(hex))
                        onNotifyMessage("Copied $hex to clipboard")
                    },
                    selectedFilter = selectedFilter,
                    onSelectFilter = { selectedFilter = it },
                    dualScreenIconBlur = dualScreenIconBlur,
                    onToggleDualScreenBlur = {
                        dualScreenIconBlur = it
                        if (it) screenMode = SimulatorScreenMode.HOME
                    }
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }

            // Bottom Action Dock
            AnimatedVisibility(
                visible = isStudioMode || showFullHud,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                StudioBottomActionDock(
                    item = item,
                    isBusy = isBusy,
                    onSaveOffline = onSaveOffline,
                    onRemoveOffline = onRemoveOffline,
                    onDownloadGallery = onDownloadGallery,
                    onOpenApplySheet = { showApplySheet = true },
                    onToggleScreensaver = onToggleScreensaver
                )
            }
        }

        if (isBusy) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xDD121218),
                modifier = Modifier.align(Alignment.Center)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(22.dp),
                        strokeWidth = 2.5.dp,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Text(
                        text = "Processing…",
                        style = MaterialTheme.typography.labelLarge,
                        color = Color.White
                    )
                }
            }
        }
    }

    // Apply Wallpaper Sheet (applies active Filter & Dual-Screen Icon Blur)
    if (showApplySheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showApplySheet = false },
            sheetState = sheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(bottom = 16.dp)
            ) {
                Text(
                    text = stringResource(R.string.sheet_apply_title),
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                )
                if (selectedFilter != WallpaperFilter.NORMAL || dualScreenIconBlur) {
                    val summary = buildString {
                        append("Filter: ${selectedFilter.label}")
                        if (dualScreenIconBlur) {
                            append(" • Dual-Screen Home Blur ON")
                        }
                    }
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 20.dp, vertical = 2.dp)
                    )
                }

                ApplyOptionRow(
                    icon = Icons.Filled.Home,
                    title = stringResource(R.string.apply_home_screen),
                    subtitle = if (dualScreenIconBlur) "Applies blurred Home icon backdrop" else null,
                    onClick = {
                        showApplySheet = false
                        onApplyWallpaper(WallpaperApplyTarget.HOME, selectedFilter, dualScreenIconBlur)
                    },
                    testTag = "apply_home_option"
                )
                ApplyOptionRow(
                    icon = Icons.Filled.Lock,
                    title = stringResource(R.string.apply_lock_screen),
                    subtitle = "Crystal-sharp lock screen image",
                    onClick = {
                        showApplySheet = false
                        onApplyWallpaper(WallpaperApplyTarget.LOCK, selectedFilter, dualScreenIconBlur)
                    },
                    testTag = "apply_lock_option"
                )
                ApplyOptionRow(
                    icon = Icons.Filled.PhonelinkSetup,
                    title = stringResource(R.string.apply_both_screens),
                    subtitle = if (dualScreenIconBlur) "Sharp Lock Screen + Blurred Home Screen" else null,
                    onClick = {
                        showApplySheet = false
                        onApplyWallpaper(WallpaperApplyTarget.BOTH, selectedFilter, dualScreenIconBlur)
                    },
                    testTag = "apply_both_option"
                )
                ApplyOptionRow(
                    icon = Icons.Filled.Crop,
                    title = stringResource(R.string.apply_system_crop),
                    onClick = {
                        showApplySheet = false
                        onSystemCropWallpaper()
                    },
                    testTag = "apply_crop_option"
                )

                HorizontalDivider(modifier = Modifier.padding(vertical = 6.dp))

                ApplyOptionRow(
                    icon = Icons.Filled.Slideshow,
                    title = if (item.isScreensaverIncluded) {
                        stringResource(R.string.apply_remove_screensaver)
                    } else {
                        stringResource(R.string.apply_add_screensaver)
                    },
                    onClick = {
                        showApplySheet = false
                        onToggleScreensaver()
                    },
                    testTag = "apply_toggle_screensaver_option"
                )

                ApplyOptionRow(
                    icon = Icons.Filled.SettingsSuggest,
                    title = stringResource(R.string.apply_open_screensaver_settings),
                    onClick = {
                        showApplySheet = false
                        onOpenDreamSettings()
                    },
                    testTag = "apply_open_dream_settings_option"
                )

                if (item.isSavedOffline) {
                    ApplyOptionRow(
                        icon = Icons.Filled.DeleteOutline,
                        title = stringResource(R.string.action_delete_offline),
                        onClick = {
                            showApplySheet = false
                            onRemoveOffline()
                        },
                        testTag = "apply_remove_offline_option"
                    )
                }
            }
        }
    }

    // Native File Share + Social Quick Share Bottom Sheet
    if (showShareSheet) {
        val shareSheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showShareSheet = false },
            sheetState = shareSheetState,
            containerColor = MaterialTheme.colorScheme.surface,
            contentWindowInsets = { WindowInsets(0, 0, 0, 0) }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = stringResource(R.string.share_sheet_title),
                    style = MaterialTheme.typography.titleLarge
                )
                Text(
                    text = stringResource(R.string.share_sheet_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Button(
                    onClick = {
                        showShareSheet = false
                        onNativeShareFile()
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("share_native_file_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Share,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.share_native_file_cta))
                }

                OutlinedButton(
                    onClick = {
                        showShareSheet = false
                        clipboardManager.setText(AnnotatedString(item.imageUrl))
                        onNotifyMessage("Wallpaper link copied to clipboard")
                    },
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("share_copy_link_button")
                ) {
                    Icon(
                        imageVector = Icons.Filled.Link,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(stringResource(R.string.share_copy_link_cta))
                }

                HorizontalDivider()

                Text(
                    text = stringResource(R.string.share_direct_social_label),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val socials = listOf(
                        "whatsapp" to "WhatsApp",
                        "telegram" to "Telegram",
                        "twitter" to "X / Twitter",
                        "reddit" to "Reddit"
                    )
                    socials.forEach { (key, label) ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showShareSheet = false
                                    onSocialShare(key)
                                }
                                .testTag("share_social_$key")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(
                                    text = label,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(6.dp))
            }
        }
    }
}

@Composable
private fun StudioTopBar(
    item: WallpaperItem,
    isStudioMode: Boolean,
    onDismiss: () -> Unit,
    onToggleStudioMode: () -> Unit,
    onToggleFavorite: () -> Unit,
    onOpenShare: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(listOf(Color(0xCC050508), Color.Transparent))
            )
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(
            onClick = onDismiss,
            modifier = Modifier
                .size(48.dp)
                .testTag("detail_back_button")
        ) {
            Surface(shape = CircleShape, color = Color(0x9916161D)) {
                Icon(
                    imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                    contentDescription = stringResource(R.string.cd_back),
                    tint = Color.White,
                    modifier = Modifier.padding(10.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .weight(1f)
                .padding(horizontal = 6.dp)
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val meta = buildString {
                append(item.category)
                if (item.width > 0 && item.height > 0) append(" • ${item.width}×${item.height}")
            }
            Text(
                text = meta,
                style = MaterialTheme.typography.labelSmall,
                color = Color(0xFFC8C5D4),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        // Studio vs Fullscreen Toggle Pill
        Surface(
            shape = RoundedCornerShape(50),
            color = Color(0xAA1B1B24),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
            modifier = Modifier
                .clip(RoundedCornerShape(50))
                .clickable(onClick = onToggleStudioMode)
                .testTag("studio_view_mode_toggle")
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Icon(
                    imageVector = if (isStudioMode) Icons.Filled.Fullscreen else Icons.Filled.PhoneAndroid,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(15.dp)
                )
                Text(
                    text = if (isStudioMode) "Full" else "Studio",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White
                )
            }
        }

        IconButton(
            onClick = onToggleFavorite,
            modifier = Modifier
                .size(48.dp)
                .testTag("detail_favorite_button")
        ) {
            Icon(
                imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                contentDescription = stringResource(R.string.cd_favorite),
                tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else Color.White
            )
        }

        IconButton(
            onClick = onOpenShare,
            modifier = Modifier
                .size(48.dp)
                .testTag("detail_share_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Share,
                contentDescription = stringResource(R.string.action_share),
                tint = Color.White
            )
        }
    }
}

@Composable
private fun StudioControlsDeck(
    activeTab: StudioTab,
    onSelectTab: (StudioTab) -> Unit,
    selectedPreset: DevicePreset,
    onSelectPreset: (DevicePreset) -> Unit,
    screenMode: SimulatorScreenMode,
    onSelectScreenMode: (SimulatorScreenMode) -> Unit,
    showSafeZones: Boolean,
    onToggleSafeZones: (Boolean) -> Unit,
    palette: MaterialYouPalette,
    isExtractingPalette: Boolean,
    onCopyHex: (String) -> Unit,
    selectedFilter: WallpaperFilter,
    onSelectFilter: (WallpaperFilter) -> Unit,
    dualScreenIconBlur: Boolean,
    onToggleDualScreenBlur: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = Color(0xEB121218),
        border = BorderStroke(1.dp, Color(0x26FFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 4.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            // 3 Studio Control Tabs
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                StudioTab.entries.forEach { tab ->
                    val selected = activeTab == tab
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = if (selected) {
                            MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                        } else {
                            Color(0x14FFFFFF)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (selected) MaterialTheme.colorScheme.primary else Color.Transparent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(50))
                            .clickable { onSelectTab(tab) }
                            .testTag("studio_tab_${tab.name.lowercase()}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.Center,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = tab.icon,
                                contentDescription = null,
                                tint = if (selected) MaterialTheme.colorScheme.primary else Color(0xFFB5B2C2),
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = tab.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (selected) Color.White else Color(0xFFB5B2C2),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            when (activeTab) {
                StudioTab.SIMULATOR -> {
                    // Home vs Lock Switcher + Safe-Zone Guides toggle
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        SimulatorModePill(
                            label = "Lock Screen",
                            icon = Icons.Filled.Lock,
                            selected = screenMode == SimulatorScreenMode.LOCK,
                            onClick = { onSelectScreenMode(SimulatorScreenMode.LOCK) },
                            testTag = "sim_mode_lock",
                            modifier = Modifier.weight(1f)
                        )
                        SimulatorModePill(
                            label = "Home Screen",
                            icon = Icons.Filled.Home,
                            selected = screenMode == SimulatorScreenMode.HOME,
                            onClick = { onSelectScreenMode(SimulatorScreenMode.HOME) },
                            testTag = "sim_mode_home",
                            modifier = Modifier.weight(1f)
                        )
                        SimulatorModePill(
                            label = "Safe Zones",
                            icon = Icons.Filled.GridOn,
                            selected = showSafeZones,
                            onClick = { onToggleSafeZones(!showSafeZones) },
                            testTag = "sim_toggle_safe_zones",
                            modifier = Modifier.weight(1f)
                        )
                    }

                    // Target Device Presets
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        contentPadding = PaddingValues(vertical = 2.dp)
                    ) {
                        items(DevicePreset.entries, key = { it.name }) { preset ->
                            val selected = selectedPreset == preset
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectPreset(preset) },
                                label = {
                                    Text(
                                        text = "${preset.label} (${preset.subtitle.substringBefore(" ")})",
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0x1CFFFFFF),
                                    labelColor = Color(0xFFD6D3E0),
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                border = null,
                                modifier = Modifier.testTag("device_preset_${preset.name.lowercase()}")
                            )
                        }
                    }
                }

                StudioTab.PALETTE -> {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = if (isExtractingPalette) {
                                "Sampling Material You pixels…"
                            } else {
                                "Tap any swatch to copy Hex code"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFFB5B2C2)
                        )
                        Icon(
                            imageVector = Icons.Filled.ContentCopy,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        palette.swatches().forEach { (name, color) ->
                            val hex = MaterialYouPalette.colorToHex(color)
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onCopyHex(hex) }
                                    .padding(vertical = 3.dp)
                                    .testTag("palette_swatch_${name.lowercase()}")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(34.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(color)
                                )
                                Text(
                                    text = name,
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 9.sp),
                                    color = Color.White,
                                    maxLines = 1
                                )
                                Text(
                                    text = hex,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontSize = 8.5.sp,
                                        fontWeight = FontWeight.Medium
                                    ),
                                    color = Color(0xFFB5B2C2),
                                    maxLines = 1
                                )
                            }
                        }
                    }
                }

                StudioTab.FILTERS -> {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(WallpaperFilter.entries, key = { it.name }) { filter ->
                            val selected = selectedFilter == filter
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectFilter(filter) },
                                label = {
                                    Text(
                                        text = filter.label,
                                        style = MaterialTheme.typography.labelSmall
                                    )
                                },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = Color(0x1CFFFFFF),
                                    labelColor = Color(0xFFD6D3E0),
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                border = null,
                                modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.BlurOn,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(18.dp)
                            )
                            Column {
                                Text(
                                    text = "Dual-Screen Icon Blur",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White
                                )
                                Text(
                                    text = "Blur Home Screen for icon readability; keep Lock sharp",
                                    style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                                    color = Color(0xFFA2A0AD),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                        Switch(
                            checked = dualScreenIconBlur,
                            onCheckedChange = onToggleDualScreenBlur,
                            modifier = Modifier.testTag("dual_screen_blur_switch")
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SimulatorModePill(
    label: String,
    icon: ImageVector,
    selected: Boolean,
    onClick: () -> Unit,
    testTag: String,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (selected) MaterialTheme.colorScheme.primary else Color(0x1EFFFFFF),
        modifier = modifier
            .height(36.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag(testTag)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 6.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (selected) MaterialTheme.colorScheme.onPrimary else Color(0xFFD6D3E0),
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp),
                color = if (selected) MaterialTheme.colorScheme.onPrimary else Color(0xFFD6D3E0),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun StudioBottomActionDock(
    item: WallpaperItem,
    isBusy: Boolean,
    onSaveOffline: () -> Unit,
    onRemoveOffline: () -> Unit,
    onDownloadGallery: () -> Unit,
    onOpenApplySheet: () -> Unit,
    onToggleScreensaver: () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(26.dp),
        color = Color(0xE614141C),
        border = BorderStroke(1.dp, Color(0x22FFFFFF)),
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 14.dp, vertical = 8.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 6.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            DetailDockAction(
                icon = if (item.isSavedOffline) Icons.Filled.CloudDone else Icons.Filled.CloudDownload,
                label = if (item.isSavedOffline) {
                    stringResource(R.string.action_saved_offline)
                } else {
                    stringResource(R.string.action_save_offline)
                },
                accentColor = if (item.isSavedOffline) MaterialTheme.colorScheme.secondary else Color.White,
                enabled = !isBusy,
                onClick = { if (item.isSavedOffline) onRemoveOffline() else onSaveOffline() },
                testTag = "detail_save_offline_button"
            )

            DetailDockAction(
                icon = Icons.Filled.Download,
                label = stringResource(R.string.action_download),
                accentColor = Color.White,
                enabled = !isBusy,
                onClick = onDownloadGallery,
                testTag = "detail_download_button"
            )

            DetailDockAction(
                icon = Icons.Filled.Wallpaper,
                label = stringResource(R.string.action_set_wallpaper),
                accentColor = MaterialTheme.colorScheme.primary,
                isPrimary = true,
                enabled = !isBusy,
                onClick = onOpenApplySheet,
                testTag = "detail_set_wallpaper_button"
            )

            DetailDockAction(
                icon = Icons.Filled.Slideshow,
                label = stringResource(R.string.nav_screensaver),
                accentColor = if (item.isScreensaverIncluded) {
                    MaterialTheme.colorScheme.tertiary
                } else {
                    Color.White
                },
                enabled = !isBusy,
                onClick = onToggleScreensaver,
                testTag = "detail_screensaver_toggle_button"
            )
        }
    }
}

@Composable
private fun DetailDockAction(
    icon: ImageVector,
    label: String,
    accentColor: Color,
    enabled: Boolean,
    onClick: () -> Unit,
    testTag: String,
    isPrimary: Boolean = false
) {
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(16.dp))
            .background(
                if (isPrimary) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                else Color.Transparent
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) accentColor else Color.Gray,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (enabled) Color.White else Color.Gray,
            maxLines = 1
        )
    }
}

@Composable
private fun ApplyOptionRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    onClick: () -> Unit,
    testTag: String
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge) },
        supportingContent = subtitle?.let {
            { Text(it, style = MaterialTheme.typography.bodySmall) }
        },
        leadingContent = {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        },
        modifier = Modifier
            .clickable(onClick = onClick)
            .testTag(testTag)
    )
}
