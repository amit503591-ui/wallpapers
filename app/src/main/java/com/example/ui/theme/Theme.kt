package com.example.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

private val DarkColorScheme = darkColorScheme(
    primary = LuminousCoral,
    onPrimary = Color(0xFF280603),
    primaryContainer = DeepCoralContainer,
    onPrimaryContainer = SoftCoralText,
    secondary = ApricotGold,
    onSecondary = Color(0xFF2D1700),
    secondaryContainer = DeepApricotContainer,
    onSecondaryContainer = SoftApricotText,
    tertiary = MistLavender,
    onTertiary = Color(0xFF1A1044),
    tertiaryContainer = DeepLavenderContainer,
    onTertiaryContainer = SoftLavenderText,
    background = ObsidianBackground,
    onBackground = WarmAlabaster,
    surface = SmokedSurface,
    onSurface = WarmAlabaster,
    surfaceVariant = ElevatedGraphite,
    onSurfaceVariant = MutedPewter,
    surfaceContainerLowest = ObsidianBackground,
    surfaceContainerLow = SmokedSurface,
    surfaceContainer = ElevatedGraphite,
    surfaceContainerHigh = HighGraphite,
    outline = SubtleOutline,
    outlineVariant = SubtleOutlineVariant
)

private val LightColorScheme = lightColorScheme(
    primary = TerracottaPrimary,
    onPrimary = Color.White,
    primaryContainer = BlushPrimaryContainer,
    onPrimaryContainer = DeepBlushText,
    secondary = AmberSecondary,
    onSecondary = Color.White,
    secondaryContainer = CreamSecondaryContainer,
    onSecondaryContainer = DeepAmberText,
    tertiary = IrisTertiary,
    onTertiary = Color.White,
    tertiaryContainer = LilacTertiaryContainer,
    onTertiaryContainer = DeepIrisText,
    background = IvoryBackground,
    onBackground = CharcoalInk,
    surface = CrispWhiteSurface,
    onSurface = CharcoalInk,
    surfaceVariant = WarmStoneContainer,
    onSurfaceVariant = SlateSecondaryText,
    surfaceContainerLowest = CrispWhiteSurface,
    surfaceContainerLow = IvoryBackground,
    surfaceContainer = WarmStoneContainer,
    surfaceContainerHigh = HighStoneContainer,
    outline = WarmOutline,
    outlineVariant = WarmOutlineVariant
)

@Composable
fun CutePicsWallsTheme(
    darkTheme: Boolean = isSystemInDarkTheme(),
    content: @Composable () -> Unit
) {
    val colorScheme = if (darkTheme) DarkColorScheme else LightColorScheme
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            WindowCompat.getInsetsController(window, view).apply {
                isAppearanceLightStatusBars = !darkTheme
                isAppearanceLightNavigationBars = !darkTheme
            }
        }
    }

    MaterialTheme(
        colorScheme = colorScheme,
        typography = Typography,
        content = content
    )
}
