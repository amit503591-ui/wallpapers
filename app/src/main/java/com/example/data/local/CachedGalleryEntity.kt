package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey
import com.example.model.WallpaperItem

/**
 * Local Room mirror of the Explore gallery feed so revisiting the gallery renders
 * immediately on startup and works offline together with Glide's 250 MB disk cache.
 */
@Entity(tableName = "cached_gallery")
data class CachedGalleryEntity(
    @PrimaryKey val id: String,
    val title: String,
    val category: String,
    val imageUrl: String,
    val thumbnailUrl: String,
    val width: Int,
    val height: Int,
    val sourcePageUrl: String,
    val sortOrder: Int,
    val cachedAt: Long
) {
    fun toDomain(): WallpaperItem = WallpaperItem(
        id = id,
        title = title,
        category = category,
        imageUrl = imageUrl,
        thumbnailUrl = thumbnailUrl,
        width = width,
        height = height,
        sourcePageUrl = sourcePageUrl
    )

    companion object {
        fun fromDomain(item: WallpaperItem, sortOrder: Int, cachedAt: Long): CachedGalleryEntity {
            return CachedGalleryEntity(
                id = item.id,
                title = item.title,
                category = item.category,
                imageUrl = item.imageUrl,
                thumbnailUrl = item.thumbnailUrl,
                width = item.width,
                height = item.height,
                sourcePageUrl = item.sourcePageUrl,
                sortOrder = sortOrder,
                cachedAt = cachedAt
            )
        }
    }
}
