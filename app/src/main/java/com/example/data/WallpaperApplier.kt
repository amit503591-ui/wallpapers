package com.example.data

import android.app.WallpaperManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import com.example.model.WallpaperApplyTarget
import com.example.model.WallpaperItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class WallpaperApplier(
    private val context: Context,
    private val storageHelper: WallpaperStorageHelper
) {

    suspend fun applyWallpaper(
        item: WallpaperItem,
        target: WallpaperApplyTarget
    ) = withContext(Dispatchers.IO) {
        val wallpaperManager = WallpaperManager.getInstance(context.applicationContext)
        val displayMetrics = context.resources.displayMetrics
        val desiredWidth = wallpaperManager.desiredMinimumWidth
            .takeIf { it > 0 } ?: displayMetrics.widthPixels
        val desiredHeight = wallpaperManager.desiredMinimumHeight
            .takeIf { it > 0 } ?: displayMetrics.heightPixels

        val rawBitmap = storageHelper.loadBitmapForWallpaper(
            item = item,
            maxWidth = desiredWidth,
            maxHeight = desiredHeight
        )
        val fittedBitmap = centerCropToAspect(
            source = rawBitmap,
            targetWidth = displayMetrics.widthPixels.coerceAtLeast(720),
            targetHeight = displayMetrics.heightPixels.coerceAtLeast(1280)
        )

        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                val flags = when (target) {
                    WallpaperApplyTarget.HOME -> WallpaperManager.FLAG_SYSTEM
                    WallpaperApplyTarget.LOCK -> WallpaperManager.FLAG_LOCK
                    WallpaperApplyTarget.BOTH -> WallpaperManager.FLAG_SYSTEM or WallpaperManager.FLAG_LOCK
                }
                wallpaperManager.setBitmap(fittedBitmap, null, true, flags)
            } else {
                wallpaperManager.setBitmap(fittedBitmap)
            }
        } finally {
            if (fittedBitmap != rawBitmap && !fittedBitmap.isRecycled) {
                fittedBitmap.recycle()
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
            // Source is wider than display: crop sides
            cropHeight = srcHeight
            cropWidth = (srcHeight * dstRatio).toInt().coerceIn(1, srcWidth)
            xOffset = (srcWidth - cropWidth) / 2
            yOffset = 0
        } else {
            // Source is taller than display: crop top/bottom
            cropWidth = srcWidth
            cropHeight = (srcWidth / dstRatio).toInt().coerceIn(1, srcHeight)
            xOffset = 0
            yOffset = (srcHeight - cropHeight) / 2
        }

        return Bitmap.createBitmap(source, xOffset, yOffset, cropWidth, cropHeight)
    }
}
