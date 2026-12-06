package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Transaction
import kotlinx.coroutines.flow.Flow

@Dao
interface CachedGalleryDao {

    @Query("SELECT * FROM cached_gallery ORDER BY sortOrder ASC")
    fun observeCachedGallery(): Flow<List<CachedGalleryEntity>>

    @Query("SELECT * FROM cached_gallery ORDER BY sortOrder ASC")
    suspend fun getCachedGalleryOnce(): List<CachedGalleryEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(items: List<CachedGalleryEntity>)

    @Query("DELETE FROM cached_gallery")
    suspend fun clearAll()

    @Transaction
    suspend fun replaceAll(items: List<CachedGalleryEntity>) {
        clearAll()
        if (items.isNotEmpty()) {
            insertAll(items)
        }
    }
}
