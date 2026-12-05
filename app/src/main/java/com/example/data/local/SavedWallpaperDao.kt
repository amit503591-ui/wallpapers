package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface SavedWallpaperDao {

    @Query("SELECT * FROM saved_wallpapers ORDER BY savedAt DESC")
    fun observeAllSaved(): Flow<List<SavedWallpaperEntity>>

    @Query("SELECT * FROM saved_wallpapers WHERE isFavorite = 1 ORDER BY savedAt DESC")
    fun observeFavorites(): Flow<List<SavedWallpaperEntity>>

    @Query("SELECT * FROM saved_wallpapers WHERE isScreensaverIncluded = 1 ORDER BY savedAt DESC")
    fun observeScreensaverWallpapers(): Flow<List<SavedWallpaperEntity>>

    @Query("SELECT * FROM saved_wallpapers WHERE isScreensaverIncluded = 1 ORDER BY savedAt DESC")
    suspend fun getScreensaverWallpapersOnce(): List<SavedWallpaperEntity>

    @Query("SELECT * FROM saved_wallpapers ORDER BY savedAt DESC")
    suspend fun getAllSavedOnce(): List<SavedWallpaperEntity>

    @Query("SELECT * FROM saved_wallpapers WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): SavedWallpaperEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(entity: SavedWallpaperEntity)

    @Query("UPDATE saved_wallpapers SET isFavorite = :isFavorite WHERE id = :id")
    suspend fun updateFavorite(id: String, isFavorite: Boolean)

    @Query("UPDATE saved_wallpapers SET isScreensaverIncluded = :included WHERE id = :id")
    suspend fun updateScreensaverIncluded(id: String, included: Boolean)

    @Query("UPDATE saved_wallpapers SET mediaStoreUri = :uri WHERE id = :id")
    suspend fun updateMediaStoreUri(id: String, uri: String)

    @Query("DELETE FROM saved_wallpapers WHERE id = :id")
    suspend fun deleteById(id: String)
}
