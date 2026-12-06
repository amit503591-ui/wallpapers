package com.example.data

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import androidx.compose.ui.graphics.Color
import com.example.model.MaterialYouPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Real-time Bitmap pixel color quantization generating a harmonious 5-color Material You palette
 * (Primary, Secondary, Accent, Surface, Text) directly on device without external dependencies.
 */
object MaterialYouPaletteExtractor {

    suspend fun extractPalette(bitmap: Bitmap): MaterialYouPalette = withContext(Dispatchers.Default) {
        val scaled = Bitmap.createScaledBitmap(bitmap, 48, 48, true)
        try {
            val buckets = HashMap<Int, LongArray>() // key -> [count, rSum, gSum, bSum]
            val width = scaled.width
            val height = scaled.height
            val pixels = IntArray(width * height)
            scaled.getPixels(pixels, 0, width, 0, 0, width, height)

            for (px in pixels) {
                val a = AndroidColor.alpha(px)
                if (a < 128) continue
                val r = AndroidColor.red(px)
                val g = AndroidColor.green(px)
                val b = AndroidColor.blue(px)
                // 4-bit per channel quantization (4096 color cubes)
                val key = ((r shr 4) shl 8) or ((g shr 4) shl 4) or (b shr 4)
                val stats = buckets.getOrPut(key) { LongArray(4) }
                stats[0] += 1L
                stats[1] += r.toLong()
                stats[2] += g.toLong()
                stats[3] += b.toLong()
            }

            if (buckets.isEmpty()) return@withContext MaterialYouPalette()

            data class SwatchCandidate(
                val rgb: Int,
                val count: Long,
                val hue: Float,
                val saturation: Float,
                val lightness: Float
            )

            val hsv = FloatArray(3)
            val candidates = buckets.values.map { stats ->
                val count = stats[0].coerceAtLeast(1L)
                val r = (stats[1] / count).toInt().coerceIn(0, 255)
                val g = (stats[2] / count).toInt().coerceIn(0, 255)
                val b = (stats[3] / count).toInt().coerceIn(0, 255)
                val rgb = AndroidColor.rgb(r, g, b)
                AndroidColor.colorToHSV(rgb, hsv)
                val maxC = max(r, max(g, b)) / 255f
                val minC = min(r, min(g, b)) / 255f
                val lightness = (maxC + minC) / 2f
                SwatchCandidate(rgb, count, hsv[0], hsv[1], lightness)
            }.sortedByDescending { it.count }

            // Primary: vibrant & prominent tone
            val primaryCandidate = candidates
                .filter { it.saturation >= 0.28f && it.lightness in 0.25f..0.78f }
                .maxByOrNull { it.count * (0.6f + it.saturation * 2.2f) }
                ?: candidates.first()

            // Secondary: distinct hue (>= 32 deg away) or complementary tonal shift
            val secondaryCandidate = candidates
                .filter {
                    hueDistance(it.hue, primaryCandidate.hue) >= 32f &&
                        it.saturation >= 0.2f &&
                        it.lightness in 0.25f..0.82f
                }
                .maxByOrNull { it.count * (0.5f + it.saturation * 1.8f) }

            val primaryColor = adjustTonalVividness(primaryCandidate.rgb, minSat = 0.45f, targetVal = 0.92f)
            val secondaryColor = if (secondaryCandidate != null) {
                adjustTonalVividness(secondaryCandidate.rgb, minSat = 0.35f, targetVal = 0.88f)
            } else {
                shiftHue(primaryCandidate.rgb, 42f, satScale = 0.8f, valTarget = 0.90f)
            }

            // Accent: highest vibrancy distinct highlight
            val accentCandidate = candidates
                .filter {
                    hueDistance(it.hue, primaryCandidate.hue) >= 65f &&
                        it.saturation >= 0.35f &&
                        it.lightness in 0.35f..0.85f
                }
                .maxByOrNull { it.saturation * 2f + (it.count.toFloat() / 400f) }

            val accentColor = if (accentCandidate != null) {
                adjustTonalVividness(accentCandidate.rgb, minSat = 0.55f, targetVal = 0.96f)
            } else {
                shiftHue(primaryCandidate.rgb, 155f, satScale = 0.85f, valTarget = 0.94f)
            }

            // Surface: deep harmonious tinted neutral derived from primary hue
            val surfaceRgb = buildTonalSurface(primaryCandidate.rgb)
            val surfaceColor = Color(surfaceRgb)

            // Text: WCAG high-contrast foreground against surface
            val textColor = if (relativeLuminance(surfaceRgb) < 0.35f) {
                Color(0xFFF7F5F2)
            } else {
                Color(0xFF14131A)
            }

            MaterialYouPalette(
                primary = Color(primaryColor),
                secondary = Color(secondaryColor),
                accent = Color(accentColor),
                surface = surfaceColor,
                text = textColor
            )
        } finally {
            if (scaled != bitmap && !scaled.isRecycled) {
                scaled.recycle()
            }
        }
    }

    private fun hueDistance(h1: Float, h2: Float): Float {
        val diff = abs(h1 - h2)
        return min(diff, 360f - diff)
    }

    private fun adjustTonalVividness(rgb: Int, minSat: Float, targetVal: Float): Int {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(rgb, hsv)
        hsv[1] = hsv[1].coerceAtLeast(minSat).coerceAtMost(0.85f)
        hsv[2] = ((hsv[2] + targetVal) / 2f).coerceIn(0.68f, 0.96f)
        return AndroidColor.HSVToColor(hsv)
    }

    private fun shiftHue(rgb: Int, degrees: Float, satScale: Float, valTarget: Float): Int {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(rgb, hsv)
        hsv[0] = (hsv[0] + degrees) % 360f
        hsv[1] = (hsv[1] * satScale).coerceIn(0.35f, 0.85f)
        hsv[2] = valTarget.coerceIn(0.70f, 0.96f)
        return AndroidColor.HSVToColor(hsv)
    }

    private fun buildTonalSurface(rgb: Int): Int {
        val hsv = FloatArray(3)
        AndroidColor.colorToHSV(rgb, hsv)
        hsv[1] = (hsv[1] * 0.35f).coerceIn(0.10f, 0.28f)
        hsv[2] = 0.16f
        return AndroidColor.HSVToColor(hsv)
    }

    private fun relativeLuminance(rgb: Int): Float {
        val r = AndroidColor.red(rgb) / 255f
        val g = AndroidColor.green(rgb) / 255f
        val b = AndroidColor.blue(rgb) / 255f
        return 0.2126f * r + 0.7152f * g + 0.0722f * b
    }
}
