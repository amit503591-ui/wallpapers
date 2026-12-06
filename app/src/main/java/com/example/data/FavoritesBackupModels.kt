package com.example.data

import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class FavoritesBackupDto(
    val version: Int = 1,
    val exportedAt: Long = System.currentTimeMillis(),
    val items: List<FavoriteBackupItemDto> = emptyList()
)

@JsonClass(generateAdapter = true)
data class FavoriteBackupItemDto(
    val id: String,
    val title: String,
    val category: String,
    val imageUrl: String,
    val thumbnailUrl: String,
    val isFavorite: Boolean = true,
    val isScreensaverIncluded: Boolean = true
)
