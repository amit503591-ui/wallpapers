package com.example.model

import java.io.File

data class WallpaperItem(
    val id: String,
    val title: String,
    val category: String,
    val imageUrl: String,
    val thumbnailUrl: String = imageUrl,
    val width: Int = 0,
    val height: Int = 0,
    val sourcePageUrl: String = "https://cutepics.24x7.hk/",
    val localFilePath: String? = null,
    val mediaStoreUri: String? = null,
    val fileSizeBytes: Long = 0L,
    val savedAt: Long = 0L,
    val isSavedOffline: Boolean = false,
    val isFavorite: Boolean = false,
    val isScreensaverIncluded: Boolean = false,
    val isImportedLocal: Boolean = false
) {
    val aspectRatio: Float
        get() {
            if (width > 0 && height > 0) {
                return (width.toFloat() / height.toFloat()).coerceIn(0.55f, 1.45f)
            }
            // Deterministic varied editorial masonry ratio when remote metadata lacks dimensions
            val bucket = (id.hashCode() and Int.MAX_VALUE) % 4
            return when (bucket) {
                0 -> 0.66f
                1 -> 0.78f
                2 -> 0.88f
                else -> 0.72f
            }
        }

    /**
     * Returns the local offline File if it exists on disk, otherwise the remote HTTPS URL.
     * Glide loads both seamlessly with full disk & memory caching.
     */
    fun preferredGlideModel(): Any {
        val localPath = localFilePath
        if (!localPath.isNullOrBlank()) {
            val file = File(localPath)
            if (file.exists() && file.length() > 0L) {
                return file
            }
        }
        return imageUrl
    }

    fun preferredThumbnailModel(): Any {
        val localPath = localFilePath
        if (!localPath.isNullOrBlank()) {
            val file = File(localPath)
            if (file.exists() && file.length() > 0L) {
                return file
            }
        }
        return thumbnailUrl.ifBlank { imageUrl }
    }
}

enum class WallpaperApplyTarget {
    HOME,
    LOCK,
    BOTH
}

enum class SavedFilter {
    ALL,
    FAVORITES,
    SCREENSAVER
}

data class ScreensaverConfig(
    val intervalSeconds: Int = 20,
    val showClock: Boolean = true,
    val shuffle: Boolean = false
)

enum class ThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}
