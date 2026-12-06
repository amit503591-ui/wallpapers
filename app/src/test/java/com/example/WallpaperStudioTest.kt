package com.example

import androidx.compose.ui.graphics.Color
import com.example.model.DevicePreset
import com.example.model.ImageQuality
import com.example.model.MaterialYouPalette
import com.example.model.WallpaperFilter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperStudioTest {

    @Test
    fun `material you colorToHex formats uppercase RRGGBB hex codes`() {
        assertEquals("#FF6B5B", MaterialYouPalette.colorToHex(Color(0xFFFF6B5B)))
        assertEquals("#000000", MaterialYouPalette.colorToHex(Color(0xFF000000)))
        assertEquals("#FFFFFF", MaterialYouPalette.colorToHex(Color(0xFFFFFFFF)))
        assertEquals("#0A1B2C", MaterialYouPalette.colorToHex(Color(0xFF0A1B2C)))
    }

    @Test
    fun `material you palette exposes five semantic swatches`() {
        val swatches = MaterialYouPalette().swatches()
        assertEquals(5, swatches.size)
        assertEquals(
            listOf("Primary", "Secondary", "Accent", "Surface", "Text"),
            swatches.map { it.first }
        )
    }

    @Test
    fun `device presets match target resolutions and ratios`() {
        assertEquals(4, DevicePreset.entries.size)
        assertEquals(1080, DevicePreset.GOOGLE_PIXEL.targetWidth)
        assertEquals(2400, DevicePreset.GOOGLE_PIXEL.targetHeight)
        assertEquals(1440, DevicePreset.GALAXY_ULTRA.targetWidth)
        assertEquals(3120, DevicePreset.GALAXY_ULTRA.targetHeight)
        assertEquals(1080, DevicePreset.STANDARD_MOBILE.targetWidth)
        assertEquals(1920, DevicePreset.STANDARD_MOBILE.targetHeight)
        assertEquals(2000, DevicePreset.TABLET_FOLDABLE.targetWidth)
        assertEquals(1f, DevicePreset.TABLET_FOLDABLE.aspectRatio, 0.001f)
    }

    @Test
    fun `image quality tiers descend in resolution`() {
        assertTrue(ImageQuality.ULTRA_HD.maxWidth > ImageQuality.FHD_1080P.maxWidth)
        assertTrue(ImageQuality.FHD_1080P.maxWidth > ImageQuality.DATA_SAVER_720P.maxWidth)
        assertEquals(5, WallpaperFilter.entries.size)
    }
}
