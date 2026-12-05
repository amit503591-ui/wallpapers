package com.example.data

import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import androidx.core.content.FileProvider
import com.bumptech.glide.Glide
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.example.BuildConfig
import com.example.model.WallpaperItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.UUID

data class OfflineSaveResult(
    val localFilePath: String,
    val width: Int,
    val height: Int,
    val fileSizeBytes: Long
)

class WallpaperStorageHelper(private val context: Context) {

    private val offlineDir: File
        get() = File(context.filesDir, "offline_wallpapers").apply {
            if (!exists()) mkdirs()
        }

    private val shareCacheDir: File
        get() = File(context.cacheDir, "shared_wallpapers").apply {
            if (!exists()) mkdirs()
        }

    /**
     * Downloads the wallpaper via Glide's optimized disk pipeline into private app storage
     * for guaranteed offline access and screensaver playback.
     */
    suspend fun saveOfflineToVault(item: WallpaperItem): OfflineSaveResult = withContext(Dispatchers.IO) {
        val targetFile = File(offlineDir, "wall_${sanitizeFileName(item.id)}.jpg")

        val existingLocal = item.localFilePath?.let { File(it) }
        if (existingLocal != null && existingLocal.exists() && existingLocal.length() > 0L) {
            if (existingLocal.absolutePath != targetFile.absolutePath) {
                existingLocal.copyTo(targetFile, overwrite = true)
            }
        } else {
            val cachedFile = Glide.with(context.applicationContext)
                .downloadOnly()
                .load(item.imageUrl)
                .submit()
                .get()

            // Verify image decodes cleanly and save normalized JPEG/original bytes
            val decodedOptions = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(cachedFile.absolutePath, decodedOptions)
            if (decodedOptions.outWidth <= 0 || decodedOptions.outHeight <= 0) {
                // Fallback decode via Glide Bitmap if server returned unusual encoding
                val bitmap = Glide.with(context.applicationContext)
                    .asBitmap()
                    .load(item.imageUrl)
                    .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                    .submit()
                    .get()
                FileOutputStream(targetFile).use { out ->
                    bitmap.compress(Bitmap.CompressFormat.JPEG, 95, out)
                }
            } else {
                cachedFile.copyTo(targetFile, overwrite = true)
            }
        }

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(targetFile.absolutePath, bounds)

        OfflineSaveResult(
            localFilePath = targetFile.absolutePath,
            width = bounds.outWidth.coerceAtLeast(item.width),
            height = bounds.outHeight.coerceAtLeast(item.height),
            fileSizeBytes = targetFile.length()
        )
    }

    /**
     * Imports a user-selected image from the zero-permission Android Photo Picker into
     * the private offline vault.
     */
    suspend fun importFromPhotoPicker(sourceUri: Uri): Pair<String, OfflineSaveResult> = withContext(Dispatchers.IO) {
        val generatedId = "local_${UUID.randomUUID().toString().take(12)}"
        val targetFile = File(offlineDir, "wall_$generatedId.jpg")

        context.contentResolver.openInputStream(sourceUri)?.use { input ->
            FileOutputStream(targetFile).use { output ->
                input.copyTo(output)
            }
        } ?: error("Unable to open selected image")

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(targetFile.absolutePath, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) {
            targetFile.delete()
            error("Selected file is not a valid image")
        }

        generatedId to OfflineSaveResult(
            localFilePath = targetFile.absolutePath,
            width = bounds.outWidth,
            height = bounds.outHeight,
            fileSizeBytes = targetFile.length()
        )
    }

    /**
     * Exports a wallpaper into the device's Pictures/CutePics Walls album using Scoped Storage
     * (MediaStore) — requires zero runtime storage permissions on Android 10+ (API 29+).
     */
    suspend fun exportToDeviceGallery(item: WallpaperItem): Uri = withContext(Dispatchers.IO) {
        val sourceFile = ensureLocalFile(item)
        val displayName = "${sanitizeFileName(item.title)}_${item.id.take(6)}.jpg"

        val resolver = context.contentResolver
        val contentValues = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, displayName)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, "${Environment.DIRECTORY_PICTURES}/CutePics Walls")
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }

        val collection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            MediaStore.Images.Media.getContentUri(MediaStore.VOLUME_EXTERNAL_PRIMARY)
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }

        val insertedUri = resolver.insert(collection, contentValues)
            ?: error("Could not create MediaStore gallery entry")

        try {
            resolver.openOutputStream(insertedUri)?.use { output ->
                FileInputStream(sourceFile).use { input ->
                    input.copyTo(output)
                }
            } ?: error("Unable to write to device gallery")

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val completeValues = ContentValues().apply {
                    put(MediaStore.Images.Media.IS_PENDING, 0)
                }
                resolver.update(insertedUri, completeValues, null, null)
            }
            insertedUri
        } catch (t: Throwable) {
            resolver.delete(insertedUri, null, null)
            throw t
        }
    }

    /**
     * Returns a FileProvider content URI scoped strictly to this app's offline/share directory
     * for Android Share sheets and the system Wallpaper Crop & Set chooser.
     */
    suspend fun getShareableUri(item: WallpaperItem): Uri = withContext(Dispatchers.IO) {
        val localFile = item.localFilePath?.let { File(it) }?.takeIf { it.exists() && it.length() > 0L }
        val fileToShare = if (localFile != null && localFile.parentFile?.name == "offline_wallpapers") {
            localFile
        } else {
            val cached = ensureLocalFile(item)
            val shareTarget = File(shareCacheDir, "share_${sanitizeFileName(item.id)}.jpg")
            cached.copyTo(shareTarget, overwrite = true)
            shareTarget
        }
        FileProvider.getUriForFile(
            context,
            "${BuildConfig.APPLICATION_ID}.fileprovider",
            fileToShare
        )
    }

    suspend fun loadBitmapForWallpaper(item: WallpaperItem, maxWidth: Int, maxHeight: Int): Bitmap =
        withContext(Dispatchers.IO) {
            val model = item.preferredGlideModel()
            val targetW = maxWidth.coerceIn(720, 2560)
            val targetH = maxHeight.coerceIn(1280, 3200)
            Glide.with(context.applicationContext)
                .asBitmap()
                .load(model)
                .diskCacheStrategy(DiskCacheStrategy.AUTOMATIC)
                .submit(targetW, targetH)
                .get()
        }

    fun deleteOfflineFile(localFilePath: String?) {
        if (localFilePath.isNullOrBlank()) return
        val file = File(localFilePath)
        if (file.exists() && file.parentFile?.name == "offline_wallpapers") {
            file.delete()
        }
    }

    suspend fun clearGlideCaches() {
        withContext(Dispatchers.IO) {
            Glide.get(context.applicationContext).clearDiskCache()
            shareCacheDir.listFiles()?.forEach { it.delete() }
        }
        withContext(Dispatchers.Main) {
            Glide.get(context.applicationContext).clearMemory()
        }
    }

    private suspend fun ensureLocalFile(item: WallpaperItem): File {
        val existing = item.localFilePath?.let { File(it) }
        if (existing != null && existing.exists() && existing.length() > 0L) {
            return existing
        }
        val cached = Glide.with(context.applicationContext)
            .downloadOnly()
            .load(item.imageUrl)
            .submit()
            .get()
        val tempFile = File(shareCacheDir, "dl_${sanitizeFileName(item.id)}.jpg")
        cached.copyTo(tempFile, overwrite = true)
        return tempFile
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.lowercase()
            .replace(Regex("[^a-z0-9_-]"), "_")
            .replace(Regex("_+"), "_")
            .trim('_')
            .ifBlank { "wallpaper" }
            .take(36)
    }
}
