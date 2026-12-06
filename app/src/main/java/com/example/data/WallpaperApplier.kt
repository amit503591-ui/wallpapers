package com.example.data

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import com.example.model.ImageQuality
import com.example.model.WallpaperApplyTarget
import com.example.model.WallpaperFilter
import com.example.model.WallpaperItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WallpaperApplier(
    private val context: Context,
    private val storageHelper: WallpaperStorageHelper
) {

    /**
     * Applies the wallpaper with optional Aesthetic Photo Filter and Dual-Screen Icon Blur:
     * When [dualScreenIconBlur] is enabled and [target] is BOTH, sets a softly blurred
     * bitmap on the Home Screen (FLAG_SYSTEM) for icon legibility and a crystal-clear
     * bitmap on the Lock Screen (FLAG_LOCK).
     */
    suspend fun applyWallpaper(
        item: WallpaperItem,
        target: WallpaperApplyTarget,
        filter: WallpaperFilter = WallpaperFilter.NORMAL,
        dualScreenIconBlur: Boolean = false,
        quality: ImageQuality = ImageQuality.ULTRA_HD
    ) = withContext(Dispatchers.IO) {
        val wallpaperManager = WallpaperManager.getInstance(context.applicationContext)
        val displayMetrics = context.resources.displayMetrics
        val desiredWidth = (wallpaperManager.desiredMinimumWidth
            .takeIf { it > 0 } ?: displayMetrics.widthPixels)
            .coerceAtMost(quality.maxWidth)
        val desiredHeight = (wallpaperManager.desiredMinimumHeight
            .takeIf { it > 0 } ?: displayMetrics.heightPixels)
            .coerceAtMost(quality.maxHeight)

        val rawBitmap = storageHelper.loadBitmapForWallpaper(
            item = item,
            maxWidth = desiredWidth,
            maxHeight = desiredHeight
        )
        val croppedBitmap = centerCropToAspect(
            source = rawBitmap,
            targetWidth = displayMetrics.widthPixels.coerceAtLeast(720),
            targetHeight = displayMetrics.heightPixels.coerceAtLeast(1280)
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                when (target) {
                    WallpaperApplyTarget.HOME -> {
                        val processed = WallpaperFilterProcessor.processBitmap(
                            source = croppedBitmap,
                            filter = filter,
                            applyHomeBlur = dualScreenIconBlur
                        )
                        try {
                            wallpaperManager.setBitmap(processed, null, true, WallpaperManager.FLAG_SYSTEM)
                        } finally {
                            if (processed != croppedBitmap && !processed.isRecycled) processed.recycle()
                        }
                    }

                    WallpaperApplyTarget.LOCK -> {
                        // Lock Screen always stays crystal sharp even when Dual-Screen Icon Blur is active
                        val processed = WallpaperFilterProcessor.processBitmap(
                            source = croppedBitmap,
                            filter = filter,
                            applyHomeBlur = false
                        )
                        try {
                            wallpaperManager.setBitmap(processed, null, true, WallpaperManager.FLAG_LOCK)
                        } finally {
                            if (processed != croppedBitmap && !processed.isRecycled) processed.recycle()
                        }
                    }

                    WallpaperApplyTarget.BOTH -> {
                        if (dualScreenIconBlur) {
                            val homeBlurred = WallpaperFilterProcessor.processBitmap(
                                source = croppedBitmap,
                                filter = filter,
                                applyHomeBlur = true
                            )
                            val lockSharp = WallpaperFilterProcessor.processBitmap(
                                source = croppedBitmap,
                                filter = filter,
                                applyHomeBlur = false
                            )
                            try {
                                wallpaperManager.setBitmap(homeBlurred, null, true, WallpaperManager.FLAG_SYSTEM)
                                wallpaperManager.setBitmap(lockSharp, null, true, WallpaperManager.FLAG_LOCK)
                            } finally {
                                if (homeBlurred != croppedBitmap && !homeBlurred.isRecycled) homeBlurred.recycle()
                                if (lockSharp != croppedBitmap && !lockSharp.isRecycled) lockSharp.recycle()
                            }
                        } else {
                            val processed = WallpaperFilterProcessor.processBitmap(
                                source = croppedBitmap,
                                filter = filter,
                                applyHomeBlur = false
                            )
                            try {
                                wallpaperManager.setBitmap(
                                    processed,
                                    null,
                                    true,
                                    WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                                )
                            } finally {
                                if (processed != croppedBitmap && !processed.isRecycled) processed.recycle()
                            }
                        }
                    }
                }
            } else {
                val processed = WallpaperFilterProcessor.processBitmap(
                    source = croppedBitmap,
                    filter = filter,
                    applyHomeBlur = dualScreenIconBlur && target != WallpaperApplyTarget.LOCK
                )
                try {
                    wallpaperManager.setBitmap(processed)
                } finally {
                    if (processed != croppedBitmap && !processed.isRecycled) processed.recycle()
                }
            }
        } finally {
            if (croppedBitmap != rawBitmap && !croppedBitmap.isRecycled) {
                croppedBitmap.recycle()
            }
        }
    }

    suspend fun buildSystemCropIntent(item: WallpaperItem): Intent {
        val uri: Uri = storageHelper.getShareableUri(item)
        val wallpaperManager = WallpaperManager.getInstance(context.applicationContext)
        return try {
            wallpaperManager.getCropAndSetWallpaperIntent(uri).apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        } catch (_: Exception) {
            Intent(Intent.ACTION_ATTACH_DATA).apply {
                setDataAndType(uri, "image/*")
                putExtra("mimeType", "image/*")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
    }

    private fun centerCropToAspect(source: Bitmap, targetWidth: Int, targetHeight: Int): Bitmap {
        val srcWidth = source.width
        val srcHeight = source.height
        if (srcWidth <= 0 || srcHeight <= 0) return source

        val srcRatio = srcWidth.toFloat() / srcHeight.toFloat()
        val dstRatio = targetWidth.toFloat() / targetHeight.toFloat()

        val cropWidth: Int
        val cropHeight: Int
        val xOffset: Int
        val yOffset: Int

        if (srcRatio > dstRatio) {
            cropHeight = srcHeight
            cropWidth = (srcHeight * dstRatio).toInt().coerceIn(1, srcWidth)
            xOffset = (srcWidth - cropWidth) / 2
            yOffset = 0
        } else {
            cropWidth = srcWidth
            cropHeight = (srcWidth / dstRatio).toInt().coerceIn(1, srcHeight)
            xOffset = 0
            yOffset = (srcHeight - cropHeight) / 2
        }

        return Bitmap.createBitmap(source, xOffset, yOffset, cropWidth, cropHeight)
    }
}
