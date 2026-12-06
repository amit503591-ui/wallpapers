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
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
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
import com.example.model.WallpaperItem
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun FullScreenScreensaverPreview(
    playlist: List<WallpaperItem>,
    config: ScreensaverConfig,
    speedSeconds: Int,
    onSpeedSelected: (Int) -> Unit,
    onSetCurrentWallpaper: (WallpaperItem) -> Unit,
    onDismiss: () -> Unit
) {
    BackHandler(onBack = onDismiss)

    var isPaused by remember { mutableStateOf(false) }
    var isShuffled by remember(config.shuffle) { mutableStateOf(config.shuffle) }
    var showControls by remember { mutableStateOf(true) }

    val ordered = remember(playlist, isShuffled) {
        if (isShuffled) playlist.shuffled() else playlist
    }
    var index by remember(ordered) { mutableIntStateOf(0) }
    var timeText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }

    // Real-time Clock & Date HUD ticker (updates every second)
    LaunchedEffect(Unit) {
        while (true) {
            val now = Date()
            timeText = SimpleDateFormat("HH:mm", Locale.getDefault()).format(now)
            dateText = SimpleDateFormat("EEEE, MMMM d", Locale.getDefault()).format(now)
            delay(1000L)
        }
    }

    // Slideshow timer honoring 3s / 5s / 10s speed & pause state
    LaunchedEffect(ordered, speedSeconds, isPaused, index) {
        if (!isPaused && ordered.size > 1) {
            delay(speedSeconds.coerceIn(3, 60) * 1000L)
            index = (index + 1) % ordered.size
        }
    }

    // Smooth Ken Burns Pan + Zoom Animation
    val infiniteTransition = rememberInfiniteTransition(label = "ambient_ken_burns")
    val kenBurnsScale by infiniteTransition.animateFloat(
        initialValue = 1.02f,
        targetValue = 1.13f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 10000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ken_burns_scale"
    )
    val kenBurnsPanX by infiniteTransition.animateFloat(
        initialValue = -18f,
        targetValue = 18f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 12000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ken_burns_pan_x"
    )
    val kenBurnsPanY by infiniteTransition.animateFloat(
        initialValue = -10f,
        targetValue = 10f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 14000, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "ken_burns_pan_y"
    )

    val activeItem = ordered.getOrNull(index % ordered.size.coerceAtLeast(1))

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) { showControls = !showControls }
            .testTag("fullscreen_screensaver_preview")
    ) {
        Crossfade(
            targetState = activeItem,
            animationSpec = tween(1000),
            label = "ambient_crossfade"
        ) { current ->
            if (current != null) {
                GlideImage(
                    model = current.preferredGlideModel(),
                    contentDescription = current.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer {
                            scaleX = if (isPaused) 1.04f else kenBurnsScale
                            scaleY = if (isPaused) 1.04f else kenBurnsScale
                            translationX = if (isPaused) 0f else kenBurnsPanX
                            translationY = if (isPaused) 0f else kenBurnsPanY
                        }
                ) { request ->
                    request.diskCacheStrategy(DiskCacheStrategy.ALL)
                }
            } else {
                Image(
                    painter = painterResource(id = R.drawable.img_empty_gallery_1796479324383),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Cinema vignette scrim for HUD readability
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(
                            Color(0x77000000),
                            Color.Transparent,
                            Color(0xCC000000)
                        )
                    )
                )
        )

        // Top Bar (Counter + Close)
        AnimatedVisibility(
            visible = showControls,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.align(Alignment.TopCenter)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color(0x99121218),
                    border = BorderStroke(1.dp, Color(0x33FFFFFF))
                ) {
                    val counter = if (ordered.isNotEmpty()) {
                        "${(index % ordered.size) + 1} / ${ordered.size}"
                    } else {
                        "Ambient Mode"
                    }
                    Text(
                        text = "Ambient Slideshow • $counter",
                        style = MaterialTheme.typography.labelMedium,
                        color = Color.White,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp)
                    )
                }

                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("slideshow_close_button")
                ) {
                    Surface(shape = CircleShape, color = Color(0x99121218)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_back),
                            tint = Color.White,
                            modifier = Modifier.padding(10.dp)
                        )
                    }
                }
            }
        }

        // Bottom Real-Time Clock HUD + Interactive Slideshow Controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            if (config.showClock) {
                Column {
                    Text(
                        text = timeText.ifBlank { "12:00" },
                        style = MaterialTheme.typography.displayMedium.copy(fontWeight = FontWeight.Bold),
                        color = Color.White
                    )
                    Text(
                        text = dateText,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFE0DDE8)
                    )
                    if (activeItem != null) {
                        Spacer(modifier = Modifier.height(2.dp))
                        Text(
                            text = activeItem.title,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFFFB870),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            AnimatedVisibility(
                visible = showControls,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color(0xCC121218),
                    border = BorderStroke(1.dp, Color(0x2EFFFFFF)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        // Speed Controls (3s, 5s, 10s) + Shuffle + Pause/Play + Next
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(3, 5, 10).forEach { sec ->
                                    val selected = speedSeconds == sec
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = if (selected) {
                                            MaterialTheme.colorScheme.primary
                                        } else {
                                            Color(0x33FFFFFF)
                                        },
                                        modifier = Modifier
                                            .clickable { onSpeedSelected(sec) }
                                            .testTag("slideshow_speed_${sec}s")
                                    ) {
                                        Text(
                                            text = "${sec}s",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (selected) {
                                                MaterialTheme.colorScheme.onPrimary
                                            } else {
                                                Color.White
                                            },
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                        )
                                    }
                                }
                            }

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                IconButton(
                                    onClick = { isShuffled = !isShuffled },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("slideshow_shuffle_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Shuffle,
                                        contentDescription = stringResource(R.string.cd_slideshow_shuffle),
                                        tint = if (isShuffled) MaterialTheme.colorScheme.primary else Color.White
                                    )
                                }

                                IconButton(
                                    onClick = { isPaused = !isPaused },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("slideshow_play_pause_button")
                                ) {
                                    Icon(
                                        imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                                        contentDescription = stringResource(R.string.cd_slideshow_play_pause),
                                        tint = Color.White
                                    )
                                }

                                if (ordered.size > 1) {
                                    IconButton(
                                        onClick = { index = (index + 1) % ordered.size },
                                        modifier = Modifier
                                            .size(44.dp)
                                            .testTag("slideshow_next_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.SkipNext,
                                            contentDescription = stringResource(R.string.cd_slideshow_next),
                                            tint = Color.White
                                        )
                                    }
                                }
                            }
                        }

                        // One-Tap Set Wallpaper Action
                        if (activeItem != null) {
                            Button(
                                onClick = { onSetCurrentWallpaper(activeItem) },
                                shape = RoundedCornerShape(16.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = MaterialTheme.colorScheme.primary,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("slideshow_set_wallpaper_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Wallpaper,
                                    contentDescription = null,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(stringResource(R.string.slideshow_set_wallpaper_cta))
                            }
                        }
                    }
                }
            }
        }
    }
}
