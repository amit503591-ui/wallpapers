package com.example.model

import androidx.compose.ui.graphics.Color

enum class DevicePreset(
    val label: String,
    val subtitle: String,
    val aspectRatio: Float, // width / height
    val targetWidth: Int,
    val targetHeight: Int,
    val cornerRadiusDp: Int,
    val isTabletOrFoldable: Boolean = false
) {
    GOOGLE_PIXEL(
        label = "Pixel",
        subtitle = "20:9 • 1080×2400",
        aspectRatio = 9f / 20f,
        targetWidth = 1080,
        targetHeight = 2400,
        cornerRadiusDp = 34
    ),
    GALAXY_ULTRA(
        label = "Galaxy Ultra",
        subtitle = "19.5:9 • 1440×3120",
        aspectRatio = 9f / 19.5f,
        targetWidth = 1440,
        targetHeight = 3120,
        cornerRadiusDp = 18
    ),
    STANDARD_MOBILE(
        label = "Standard",
        subtitle = "16:9 • 1080×1920",
        aspectRatio = 9f / 16f,
        targetWidth = 1080,
        targetHeight = 1920,
        cornerRadiusDp = 24
    ),
    TABLET_FOLDABLE(
        label = "Fold / Tablet",
        subtitle = "1:1 • 2000×2000",
        aspectRatio = 1f,
        targetWidth = 2000,
        targetHeight = 2000,
        cornerRadiusDp = 22,
        isTabletOrFoldable = true
    )
}

enum class SimulatorScreenMode {
    HOME,
    LOCK
}

enum class WallpaperFilter(val label: String) {
    NORMAL("Normal"),
    AMOLED_BLACK("AMOLED Black"),
    RETRO_FILM("Retro Film"),
    SOFT_GLOW("Soft Glow"),
    CYBER_VIVID("Cyber Vivid")
}

enum class ImageQuality(
    val label: String,
    val subtitle: String,
    val maxWidth: Int,
    val maxHeight: Int
) {
    ULTRA_HD("Ultra HD", "Original full-res", 2560, 3840),
    FHD_1080P("FHD 1080p", "Balanced quality", 1080, 2400),
    DATA_SAVER_720P("Data Saver", "720p lightweight", 720, 1440)
}

data class MaterialYouPalette(
    val primary: Color = Color(0xFFFF6B5B),
    val secondary: Color = Color(0xFFFFB870),
    val accent: Color = Color(0xFFA89BFF),
    val surface: Color = Color(0xFF1F1E28),
    val text: Color = Color(0xFFF7F5F2)
) {
    fun swatches(): List<Pair<String, Color>> = listOf(
        "Primary" to primary,
        "Secondary" to secondary,
        "Accent" to accent,
        "Surface" to surface,
        "Text" to text
    )

    companion object {
        fun colorToHex(color: Color): String {
            val r = (color.red * 255f).toInt().coerceIn(0, 255)
            val g = (color.green * 255f).toInt().coerceIn(0, 255)
            val b = (color.blue * 255f).toInt().coerceIn(0, 255)
            return String.format("#%02X%02X%02X", r, g, b)
        }
    }
}

data class StudioSettings(
    val storageQuotaMb: Int = 250,
    val imageQuality: ImageQuality = ImageQuality.ULTRA_HD,
    val slideshowSpeedSeconds: Int = 5
)
