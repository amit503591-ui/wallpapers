package com.example.data

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Paint
import androidx.compose.ui.graphics.ColorFilter
import com.example.model.WallpaperFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Random

/**
 * Provides matching real-time Compose ColorFilter previews and production Bitmap baking
 * for Aesthetic Photo Filters + Dual-Screen Home Icon Gaussian Blur.
 */
object WallpaperFilterProcessor {

    fun composeColorFilter(filter: WallpaperFilter): ColorFilter? {
        if (filter == WallpaperFilter.NORMAL) return null
        val androidMatrix = buildAndroidColorMatrix(filter)
        return ColorFilter.colorMatrix(androidx.compose.ui.graphics.ColorMatrix(androidMatrix.array))
    }

    fun buildAndroidColorMatrix(filter: WallpaperFilter): ColorMatrix {
        return when (filter) {
            WallpaperFilter.NORMAL -> ColorMatrix()

            WallpaperFilter.AMOLED_BLACK -> {
                // High contrast + deep true-black shadow crush for zero-backlight OLED screens
                val contrast = 1.38f
                val translate = (-0.5f * contrast + 0.5f) * 255f - 22f
                ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, translate,
                        0f, contrast, 0f, 0f, translate,
                        0f, 0f, contrast, 0f, translate,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            }

            WallpaperFilter.RETRO_FILM -> {
                // Warm vintage tone with subtle faded contrast and golden highlights
                val sat = ColorMatrix().apply { setSaturation(0.82f) }
                val warm = ColorMatrix(
                    floatArrayOf(
                        1.08f, 0.05f, 0f, 0f, 10f,
                        0.02f, 1.02f, 0f, 0f, 4f,
                        0f, 0.02f, 0.86f, 0f, -6f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                sat.postConcat(warm)
                sat
            }

            WallpaperFilter.SOFT_GLOW -> {
                // Ethereal pastel luminance lift with gentle dreamy wash
                val sat = ColorMatrix().apply { setSaturation(0.92f) }
                val glow = ColorMatrix(
                    floatArrayOf(
                        1.06f, 0.03f, 0.03f, 0f, 16f,
                        0.02f, 1.05f, 0.03f, 0f, 14f,
                        0.03f, 0.02f, 1.09f, 0f, 18f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                sat.postConcat(glow)
                sat
            }

            WallpaperFilter.CYBER_VIVID -> {
                // Punchy high-saturation neon-pop contrast
                val sat = ColorMatrix().apply { setSaturation(1.48f) }
                val punch = ColorMatrix(
                    floatArrayOf(
                        1.14f, 0f, 0f, 0f, -8f,
                        0f, 1.10f, 0f, 0f, -4f,
                        0f, 0f, 1.18f, 0f, 6f,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
                sat.postConcat(punch)
                sat
            }
        }
    }

    /**
     * Bakes the chosen aesthetic filter and optional Home-Screen Gaussian Icon Blur into a
     * fresh Bitmap ready for WallpaperManager or MediaStore export.
     */
    suspend fun processBitmap(
        source: Bitmap,
        filter: WallpaperFilter,
        applyHomeBlur: Boolean
    ): Bitmap = withContext(Dispatchers.Default) {
        if (filter == WallpaperFilter.NORMAL && !applyHomeBlur) {
            return@withContext source
        }

        val config = source.config ?: Bitmap.Config.ARGB_8888
        val output = Bitmap.createBitmap(source.width, source.height, config)
        val canvas = Canvas(output)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)

        if (filter != WallpaperFilter.NORMAL) {
            paint.colorFilter = ColorMatrixColorFilter(buildAndroidColorMatrix(filter))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)

        // Subtle procedural film grain for Retro Film preset
        if (filter == WallpaperFilter.RETRO_FILM) {
            applySubtleFilmGrain(canvas, output.width, output.height)
        }

        if (applyHomeBlur) {
            val blurred = fastDownscaleBlur(output, radiusPasses = 3)
            if (blurred != output && !output.isRecycled) {
                output.recycle()
            }
            blurred
        } else {
            output
        }
    }

    private fun applySubtleFilmGrain(canvas: Canvas, width: Int, height: Int) {
        val grainPaint = Paint().apply { strokeWidth = 2f }
        val rng = Random(42L)
        val samples = ((width * height) / 420).coerceIn(800, 4500)
        for (i in 0 until samples) {
            val x = rng.nextInt(width).toFloat()
            val y = rng.nextInt(height).toFloat()
            grainPaint.color = if (rng.nextBoolean()) 0x18FFFFFF else 0x1A000000
            canvas.drawPoint(x, y, grainPaint)
        }
    }

    /**
     * Pure-Kotlin API-24+ compatible smooth Gaussian-like blur using progressive bilinear
     * downsampling + box-pass softening so Home Screen app icons remain effortlessly readable.
     */
    private fun fastDownscaleBlur(source: Bitmap, radiusPasses: Int): Bitmap {
        val origW = source.width
        val origH = source.height
        val smallW = (origW / 12).coerceAtLeast(36)
        val smallH = (origH / 12).coerceAtLeast(36)

        var current = Bitmap.createScaledBitmap(source, smallW, smallH, true)
        repeat(radiusPasses) {
            val next = boxBlurPass(current)
            if (next != current && !current.isRecycled) current.recycle()
            current = next
        }
        val upscaled = Bitmap.createScaledBitmap(current, origW, origH, true)
        if (current != upscaled && !current.isRecycled) current.recycle()
        return upscaled
    }

    private fun boxBlurPass(src: Bitmap): Bitmap {
        val w = src.width
        val h = src.height
        val pixels = IntArray(w * h)
        val out = IntArray(w * h)
        src.getPixels(pixels, 0, w, 0, 0, w, h)

        for (y in 0 until h) {
            for (x in 0 until w) {
                var r = 0
                var g = 0
                var b = 0
                var count = 0
                for (dy in -1..1) {
                    val ny = (y + dy).coerceIn(0, h - 1)
                    val rowOffset = ny * w
                    for (dx in -1..1) {
                        val nx = (x + dx).coerceIn(0, w - 1)
                        val px = pixels[rowOffset + nx]
                        r += (px shr 16) and 0xFF
                        g += (px shr 8) and 0xFF
                        b += px and 0xFF
                        count++
                    }
                }
                out[y * w + x] = (0xFF shl 24) or ((r / count) shl 16) or ((g / count) shl 8) or (b / count)
            }
        }
        return Bitmap.createBitmap(out, w, h, Bitmap.Config.ARGB_8888)
    }
}
