package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Crop
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PhonelinkSetup
import androidx.compose.material.icons.filled.SettingsSuggest
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Slideshow
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.R
import com.example.model.ScreensaverConfig
import com.example.model.WallpaperApplyTarget
import com.example.model.WallpaperItem
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalGlideComposeApi::class, ExperimentalMaterial3Api::class)
@Composable
fun WallpaperDetailOverlay(
    item: WallpaperItem,
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onSaveOffline: () -> Unit,
    onRemoveOffline: () -> Unit,
    onDownloadGallery: () -> Unit,
    onApplyWallpaper: (WallpaperApplyTarget) -> Unit,
    onSystemCropWallpaper: () -> Unit,
    onToggleScreensaver: () -> Unit,
    onOpenDreamSettings: () -> Unit,
    onToggleFavorite: () -> Unit,
    onShare: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var showHud by remember { mutableStateOf(true) }
    var showApplySheet by remember { mutableStateOf(false) }
    var scale by remember(item.id) { mutableFloatStateOf(1f) }
    var offset by remember(item.id) { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
            .pointerInput(item.id) {
                detectTapGestures(
                    onTap = { showHud = !showHud },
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
                    offset = if (nextScale <= 1.02f) {
                        Offset.Zero
                    } else {
                        offset + pan
                    }
                }
            }
    ) {
        GlideImage(
            model = item.preferredGlideModel(),
            contentDescription = item.title,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                }
        ) { request ->
            request.diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
        }

        // Top Bar Overlay
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color(0xCC0A0A0D), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_back_button")
                ) {
                    Surface(shape = CircleShape, color = Color(0x8816161D)) {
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
                        .padding(horizontal = 8.dp)
                ) {
                    Text(
                        text = item.title,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    val meta = buildString {
                        append(item.category)
                        if (item.width > 0 && item.height > 0) {
                            append(" • ${item.width}×${item.height}")
                        }
                        if (item.isSavedOffline) {
                            append(" • Offline")
                        }
                    }
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFC8C5D4),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                IconButton(
                    onClick = onToggleFavorite,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_favorite_button")
                ) {
                    Surface(shape = CircleShape, color = Color(0x8816161D)) {
                        Icon(
                            imageVector = if (item.isFavorite) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                            contentDescription = stringResource(R.string.cd_favorite),
                            tint = if (item.isFavorite) MaterialTheme.colorScheme.primary else Color.White,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onShare,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("detail_share_button")
                ) {
                    Surface(shape = CircleShape, color = Color(0x8816161D)) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = stringResource(R.string.action_share),
                            tint = Color.White,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Bottom Floating Glassmorphic Action Dock
        AnimatedVisibility(
            visible = showHud,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.BottomCenter)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color(0xE60A0A0D))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 16.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(28.dp),
                    color = Color(0xDD1A1A23),
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 10.dp),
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
                            onClick = {
                                if (item.isSavedOffline) onRemoveOffline() else onSaveOffline()
                            },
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
                            onClick = { showApplySheet = true },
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
        }

        if (isBusy) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color(0xCC16161D),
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
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
                )

                ApplyOptionRow(
                    icon = Icons.Filled.Home,
                    title = stringResource(R.string.apply_home_screen),
                    onClick = {
                        showApplySheet = false
                        onApplyWallpaper(WallpaperApplyTarget.HOME)
                    },
                    testTag = "apply_home_option"
                )
                ApplyOptionRow(
                    icon = Icons.Filled.Lock,
                    title = stringResource(R.string.apply_lock_screen),
                    onClick = {
                        showApplySheet = false
                        onApplyWallpaper(WallpaperApplyTarget.LOCK)
                    },
                    testTag = "apply_lock_option"
                )
                ApplyOptionRow(
                    icon = Icons.Filled.PhonelinkSetup,
                    title = stringResource(R.string.apply_both_screens),
                    onClick = {
                        showApplySheet = false
                        onApplyWallpaper(WallpaperApplyTarget.BOTH)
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
            .clip(RoundedCornerShape(18.dp))
            .background(
                if (isPrimary) MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                else Color.Transparent
            )
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 8.dp)
            .testTag(testTag),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (enabled) accentColor else Color.Gray,
            modifier = Modifier.size(22.dp)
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
    onClick: () -> Unit,
    testTag: String
) {
    ListItem(
        headlineContent = { Text(title, style = MaterialTheme.typography.bodyLarge) },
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

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun FullScreenScreensaverPreview(
    playlist: List<WallpaperItem>,
    config: ScreensaverConfig,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    val ordered = remember(playlist, config.shuffle) {
        if (config.shuffle) playlist.shuffled() else playlist
    }
    var index by remember(ordered) { mutableIntStateOf(0) }
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    LaunchedEffect(ordered, config.intervalSeconds) {
        while (true) {
            val now = Date()
            timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
            dateText = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now)
            delay(config.intervalSeconds.coerceAtLeast(5) * 1000L)
            if (ordered.size > 1) {
                index = (index + 1) % ordered.size
            }
        }
    }

    val infiniteTransition = rememberInfiniteTransition(label = "fullscreen_ken_burns")
    val kenBurnsScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.09f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 9000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "fullscreen_scale"
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF0A0A0D))
            .clickable(onClick = onDismiss)
            .testTag("fullscreen_screensaver_preview")
    ) {
        val item = ordered.getOrNull(index % ordered.size.coerceAtLeast(1))
        Crossfade(
            targetState = item,
            animationSpec = tween(1100),
            label = "fullscreen_crossfade"
        ) { current ->
            if (current != null) {
                GlideImage(
                    model = current.preferredGlideModel(),
                    contentDescription = current.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = kenBurnsScale
                            scaleY = kenBurnsScale
                        }
                )
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_gallery_1796479324383),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color.Transparent, Color(0xBB0A0A0D))
                    )
                )
        )

        if (config.showClock) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .navigationBarsPadding()
                    .padding(horizontal = 28.dp, vertical = 40.dp)
            ) {
                Text(
                    text = timeText.ifBlank { "12:00" },
                    style = MaterialTheme.typography.displaySmall.copy(fontWeight = FontWeight.Bold),
                    color = Color.White
                )
                Text(
                    text = dateText,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color(0xFFD6D3DF)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Tap anywhere to exit preview",
                    style = MaterialTheme.typography.labelMedium,
                    color = Color(0xFFFFB870)
                )
            }
        }
    }
}
