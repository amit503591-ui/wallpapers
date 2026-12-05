package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.WallpaperItem

@Entity(tableName = "saved_wallpapers")
data class SavedWallpaperEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val remoteUrl: String,
    val thumbnailUrl: String,
    val localFilePath: String,
    val mediaStoreUri: String? = null,
    val width: Int = 0,
    val height: Int = 0,
    val fileSizeBytes: Long = 0L,
    val savedAt: Long = System.currentTimeMillis(),
    val isFavorite: Boolean = false,
    val isScreensaverIncluded: Boolean = true,
    val isImportedLocal: Boolean = false
) {
    fun toDomain(): WallpaperItem = WallpaperItem(
        id = id,
        title = title,
        category = category,
        imageUrl = remoteUrl,
        thumbnailUrl = thumbnailUrl,
        width = width,
        height = height,
        localFilePath = localFilePath,
        mediaStoreUri = mediaStoreUri,
        fileSizeBytes = fileSizeBytes,
        savedAt = savedAt,
        isSavedOffline = true,
        isFavorite = isFavorite,
        isScreensaverIncluded = isScreensaverIncluded,
        isImportedLocal = isImportedLocal
    )
}
