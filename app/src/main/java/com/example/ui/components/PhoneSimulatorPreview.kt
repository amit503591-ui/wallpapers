package com.example.ui.components

import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BatteryFull
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CameraAlt
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.FlashlightOn
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.SignalCellularAlt
import androidx.compose.material.icons.filled.WbSunny
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.bumptech.glide.Glide
import com.bumptech.glide.integration.compose.ExperimentalGlideComposeApi
import com.bumptech.glide.integration.compose.GlideImage
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.data.WallpaperFilterProcessor
import com.example.model.DevicePreset
import com.example.model.MaterialYouPalette
import com.example.model.SimulatorScreenMode
import com.example.model.WallpaperFilter
import com.example.model.WallpaperItem
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalGlideComposeApi::class)
@Composable
fun PhoneSimulatorPreview(
    item: WallpaperItem,
    devicePreset: DevicePreset,
    screenMode: SimulatorScreenMode,
    showSafeZones: Boolean,
    filter: WallpaperFilter,
    dualScreenIconBlur: Boolean,
    palette: MaterialYouPalette,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val outerCorner = (devicePreset.cornerRadiusDp + 5).dp
    val innerCorner = devicePreset.cornerRadiusDp.dp
    val shouldBlurHome = screenMode == SimulatorScreenMode.HOME && dualScreenIconBlur
    val colorFilter = remember(filter) { WallpaperFilterProcessor.composeColorFilter(filter) }

    val now = remember { Date() }
    val timeHour = remember(now) { SimpleDateFormat("HH", Locale.getDefault()).format(now) }
    val timeMinute = remember(now) { SimpleDateFormat("mm", Locale.getDefault()).format(now) }
    val timeShort = remember(now) { SimpleDateFormat("HH:mm", Locale.getDefault()).format(now) }
    val dateShort = remember(now) { SimpleDateFormat("EEE, MMM d", Locale.getDefault()).format(now) }

    // Interactive Lock Screen notification & clock style states
    var stackedClockStyle by remember { mutableStateOf(true) }
    var expandedNotifIndex by remember { mutableIntStateOf(-1) }

    // Realistic Hardware Device Frame
    Surface(
        modifier = modifier
            .aspectRatio(devicePreset.aspectRatio)
            .testTag("phone_simulator_bezel"),
        shape = RoundedCornerShape(outerCorner),
        color = Color(0xFF14151A),
        border = BorderStroke(
            width = 2.5.dp,
            brush = Brush.linearGradient(
                colors = listOf(
                    Color(0xFF5A5D6B),
                    Color(0xFF282A33),
                    Color(0xFF4B4E5B)
                )
            )
        ),
        shadowElevation = 18.dp
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(6.dp)
                .clip(RoundedCornerShape(innerCorner))
                .background(Color.Black)
        ) {
            // Wallpaper Layer with Live Aesthetic Filter + Optional Home Screen Gaussian Blur
            val wallpaperModifier = Modifier
                .fillMaxSize()
                .then(
                    if (shouldBlurHome && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Modifier.blur(12.dp)
                    } else {
                        Modifier
                    }
                )

            GlideImage(
                model = item.preferredGlideModel(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                colorFilter = colorFilter,
                modifier = wallpaperModifier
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

            // Aesthetic Filter Atmosphere Overlays
            if (filter == WallpaperFilter.RETRO_FILM) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color.Transparent, Color(0x55221608))
                            )
                        )
                )
            } else if (filter == WallpaperFilter.SOFT_GLOW) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.radialGradient(
                                colors = listOf(Color(0x38FFF5EE), Color.Transparent)
                            )
                        )
                )
            }

            // Soft glass scrim for Dual-Screen Icon Blur (ensures readability on API 24-30 too)
            if (shouldBlurHome) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                Color(0x1F000000)
                            } else {
                                Color(0x4D0D0D14)
                            }
                        )
                )
            }

            // Android Status Bar + Punch-Hole Camera
            SimulatorStatusBar(
                timeText = timeShort,
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 8.dp)
            )

            // Home Screen vs Lock Screen Interactive UI
            if (screenMode == SimulatorScreenMode.LOCK) {
                SimulatorLockScreenOverlay(
                    timeHour = timeHour,
                    timeMinute = timeMinute,
                    timeShort = timeShort,
                    dateShort = dateShort,
                    stackedClock = stackedClockStyle,
                    expandedNotifIndex = expandedNotifIndex,
                    palette = palette,
                    onToggleClockStyle = { stackedClockStyle = !stackedClockStyle },
                    onToggleNotif = { idx ->
                        expandedNotifIndex = if (expandedNotifIndex == idx) -1 else idx
                    },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                SimulatorHomeScreenOverlay(
                    timeShort = timeShort,
                    dateShort = dateShort,
                    isTablet = devicePreset.isTabletOrFoldable,
                    palette = palette,
                    modifier = Modifier.fillMaxSize()
                )
            }

            // Safe-Zone Overlays (Camera Punch-Hole, Clock Zone, Bottom Dock Safe Margin)
            AnimatedVisibility(
                visible = showSafeZones,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier.fillMaxSize()
            ) {
                SimulatorSafeZoneOverlay(
                    modifier = Modifier
                        .fillMaxSize()
                        .testTag("simulator_safe_zones_overlay")
                )
            }

            // Bottom Gesture Pill
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 7.dp)
                    .width(72.dp)
                    .height(3.5.dp)
                    .clip(RoundedCornerShape(50))
                    .background(Color.White.copy(alpha = 0.85f))
            )
        }
    }
}

@Composable
private fun SimulatorStatusBar(
    timeText: String,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier) {
        Text(
            text = timeText,
            color = Color.White,
            fontSize = 10.sp,
            fontWeight = FontWeight.SemiBold,
            modifier = Modifier.align(Alignment.CenterStart)
        )

        // Realistic Punch-Hole Camera Cutout
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(11.dp)
                .clip(CircleShape)
                .background(Color(0xFF060608))
                .padding(2.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Box(
                modifier = Modifier
                    .size(4.dp)
                    .clip(CircleShape)
                    .background(Color(0xFF1E293B))
            )
        }

        Row(
            modifier = Modifier.align(Alignment.CenterEnd),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Filled.SignalCellularAlt,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(11.dp)
            )
            Icon(
                imageVector = Icons.Filled.Wifi,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(11.dp)
            )
            Icon(
                imageVector = Icons.Filled.BatteryFull,
                contentDescription = null,
                tint = Color.White,
                modifier = Modifier.size(11.dp)
            )
        }
    }
}

@Composable
private fun SimulatorLockScreenOverlay(
    timeHour: String,
    timeMinute: String,
    timeShort: String,
    dateShort: String,
    stackedClock: Boolean,
    expandedNotifIndex: Int,
    palette: MaterialYouPalette,
    onToggleClockStyle: () -> Unit,
    onToggleNotif: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Box(modifier = modifier.padding(horizontal = 14.dp, vertical = 28.dp)) {
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(top = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Icon(
                imageVector = Icons.Filled.Lock,
                contentDescription = null,
                tint = palette.text.copy(alpha = 0.9f),
                modifier = Modifier.size(14.dp)
            )
            Spacer(modifier = Modifier.height(6.dp))

            // Tappable Clock Widget (switches between Stacked Pixel Clock & Compact Clock)
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .clip(RoundedCornerShape(14.dp))
                    .clickable(onClick = onToggleClockStyle)
                    .padding(horizontal = 10.dp, vertical = 4.dp)
                    .testTag("simulator_lock_clock")
            ) {
                if (stackedClock) {
                    Text(
                        text = timeHour,
                        color = palette.primary,
                        fontSize = 44.sp,
                        lineHeight = 42.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = timeMinute,
                        color = palette.text,
                        fontSize = 44.sp,
                        lineHeight = 42.sp,
                        fontWeight = FontWeight.Bold
                    )
                } else {
                    Text(
                        text = timeShort,
                        color = palette.primary,
                        fontSize = 36.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = "$dateShort • 22°",
                    color = palette.text.copy(alpha = 0.92f),
                    fontSize = 10.sp,
                    fontWeight = FontWeight.Medium
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Interactive Material You Notification Chips
            val notifications = listOf(
                Triple(Icons.Filled.Notifications, "CutePics Daily", "New 4K wallpapers just arrived"),
                Triple(Icons.Filled.ChatBubble, "Messages", "Love this Material You palette!")
            )
            notifications.forEachIndexed { idx, (icon, title, body) ->
                val expanded = expandedNotifIndex == idx
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = palette.surface.copy(alpha = 0.84f),
                    border = BorderStroke(0.75.dp, palette.primary.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 3.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onToggleNotif(idx) }
                        .testTag("simulator_notif_$idx")
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(22.dp)
                                .clip(CircleShape)
                                .background(palette.primary.copy(alpha = 0.25f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = palette.primary,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                color = palette.text,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = body,
                                color = palette.text.copy(alpha = 0.78f),
                                fontSize = 9.sp,
                                maxLines = if (expanded) 2 else 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }

        // Bottom Lock Screen Shortcuts
        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .padding(bottom = 10.dp),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            LockShortcutBadge(icon = Icons.Filled.FlashlightOn, palette = palette)
            LockShortcutBadge(icon = Icons.Filled.CameraAlt, palette = palette)
        }
    }
}

@Composable
private fun LockShortcutBadge(
    icon: ImageVector,
    palette: MaterialYouPalette
) {
    Surface(
        shape = CircleShape,
        color = palette.surface.copy(alpha = 0.82f),
        border = BorderStroke(0.75.dp, palette.primary.copy(alpha = 0.4f)),
        modifier = Modifier.size(30.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = palette.text,
                modifier = Modifier.size(14.dp)
            )
        }
    }
}

@Composable
private fun SimulatorHomeScreenOverlay(
    timeShort: String,
    dateShort: String,
    isTablet: Boolean,
    palette: MaterialYouPalette,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier.padding(horizontal = 12.dp, vertical = 26.dp),
        verticalArrangement = Arrangement.SpaceBetween
    ) {
        // Material You Clock & Weather Pill Widget
        Surface(
            shape = RoundedCornerShape(18.dp),
            color = palette.surface.copy(alpha = 0.76f),
            border = BorderStroke(0.75.dp, palette.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = 4.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = dateShort,
                        color = palette.text.copy(alpha = 0.85f),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.Medium
                    )
                    Text(
                        text = timeShort,
                        color = palette.primary,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.WbSunny,
                        contentDescription = null,
                        tint = palette.secondary,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = "22°",
                        color = palette.text,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }

        Spacer(modifier = Modifier.weight(1f))

        // Themed App Icon Grid (4x2 on phones, 4x1 compact on square foldable)
        val appRow1 = listOf(
            Icons.Filled.CalendarMonth to palette.primary,
            Icons.Filled.PhotoLibrary to palette.secondary,
            Icons.Filled.Mail to palette.accent,
            Icons.Filled.Schedule to palette.primary
        )
        val appRow2 = listOf(
            Icons.Filled.CameraAlt to palette.secondary,
            Icons.Filled.MusicNote to palette.accent,
            Icons.Filled.Notifications to palette.primary,
            Icons.Filled.Settings to palette.secondary
        )

        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SimulatorIconRow(icons = appRow1, surface = palette.surface)
            if (!isTablet) {
                SimulatorIconRow(icons = appRow2, surface = palette.surface)
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Material You Themed Google Search Pill
        Surface(
            shape = RoundedCornerShape(50),
            color = palette.surface.copy(alpha = 0.88f),
            border = BorderStroke(0.75.dp, palette.primary.copy(alpha = 0.45f)),
            modifier = Modifier
                .fillMaxWidth()
                .height(28.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = null,
                        tint = palette.primary,
                        modifier = Modifier.size(13.dp)
                    )
                    Text(
                        text = "Search",
                        color = palette.text.copy(alpha = 0.72f),
                        fontSize = 9.5.sp
                    )
                }
                Icon(
                    imageVector = Icons.Filled.Mic,
                    contentDescription = null,
                    tint = palette.secondary,
                    modifier = Modifier.size(13.dp)
                )
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        // Bottom App Dock
        val dockIcons = listOf(
            Icons.Filled.Call to palette.primary,
            Icons.Filled.ChatBubble to palette.secondary,
            Icons.Filled.Public to palette.accent,
            Icons.Filled.CameraAlt to palette.primary
        )
        SimulatorIconRow(
            icons = dockIcons,
            surface = palette.surface.copy(alpha = 0.92f),
            modifier = Modifier.padding(bottom = 8.dp)
        )
    }
}

@Composable
private fun SimulatorIconRow(
    icons: List<Pair<ImageVector, Color>>,
    surface: Color,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        icons.forEach { (icon, tint) ->
            Surface(
                shape = CircleShape,
                color = surface.copy(alpha = 0.88f),
                border = BorderStroke(0.6.dp, tint.copy(alpha = 0.4f)),
                modifier = Modifier.size(30.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun SimulatorSafeZoneOverlay(modifier: Modifier = Modifier) {
    Box(modifier = modifier) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            val dash = PathEffect.dashPathEffect(floatArrayOf(10f, 8f), 0f)
            val stroke = Stroke(width = 2.dp.toPx(), pathEffect = dash)
            val cameraColor = Color(0xFFFF5252)
            val clockColor = Color(0xFF38BDF8)
            val dockColor = Color(0xFFFBBF24)

            // Punch-hole camera safe zone
            val camW = size.width * 0.24f
            val camH = size.height * 0.065f
            drawRoundRect(
                color = cameraColor,
                topLeft = Offset((size.width - camW) / 2f, 4.dp.toPx()),
                size = Size(camW, camH),
                cornerRadius = CornerRadius(12.dp.toPx()),
                style = stroke
            )

            // Clock & widget safe zone
            drawRoundRect(
                color = clockColor,
                topLeft = Offset(size.width * 0.08f, size.height * 0.09f),
                size = Size(size.width * 0.84f, size.height * 0.27f),
                cornerRadius = CornerRadius(14.dp.toPx()),
                style = stroke
            )

            // Bottom app dock safe margin
            drawRoundRect(
                color = dockColor,
                topLeft = Offset(size.width * 0.06f, size.height * 0.78f),
                size = Size(size.width * 0.88f, size.height * 0.19f),
                cornerRadius = CornerRadius(14.dp.toPx()),
                style = stroke
            )
        }

        SafeZoneTag(
            label = "CAMERA ZONE",
            color = Color(0xFFFF5252),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 24.dp)
        )
        SafeZoneTag(
            label = "CLOCK / WIDGET SAFE ZONE",
            color = Color(0xFF38BDF8),
            modifier = Modifier
                .align(Alignment.TopCenter)
                .padding(top = 112.dp)
        )
        SafeZoneTag(
            label = "DOCK SAFE MARGIN",
            color = Color(0xFFFBBF24),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 66.dp)
        )
    }
}

@Composable
private fun SafeZoneTag(
    label: String,
    color: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(6.dp),
        color = Color(0xCC0A0A0D),
        border = BorderStroke(0.75.dp, color),
        modifier = modifier
    ) {
        Text(
            text = label,
            color = color,
            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}
