package com.example.data

import android.net.Uri
import com.example.data.local.SavedWallpaperDao
import com.example.data.local.SavedWallpaperEntity
import com.example.data.local.ScreensaverPreferences
import com.example.data.remote.CutePicsApiService
import com.example.data.remote.CutePicsHtmlParser
import com.example.data.remote.GenericWallpaperDto
import com.example.data.remote.GenericWallpaperResponseDto
import com.example.data.remote.NetworkModule
import com.example.data.remote.WpMediaDto
import com.example.model.ScreensaverConfig
import com.example.model.WallpaperApplyTarget
import com.example.model.WallpaperItem
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.IOException
import java.net.URLEncoder

class WallpaperRepository(
    private val apiService: CutePicsApiService,
    private val savedDao: SavedWallpaperDao,
    private val storageHelper: WallpaperStorageHelper,
    private val wallpaperApplier: WallpaperApplier,
    private val screensaverPreferences: ScreensaverPreferences
) {

    val savedWallpapersFlow: Flow<List<WallpaperItem>> =
        savedDao.observeAllSaved().map { entities -> entities.map { it.toDomain() } }

    val screensaverConfigFlow: Flow<ScreensaverConfig> = screensaverPreferences.configFlow

    /**
     * Fetches wallpapers from https://cutepics.24x7.hk/ via Retrofit using a real multi-endpoint
     * discovery strategy: WordPress REST JSON -> Generic JSON Feed -> HTML Gallery Parsing.
     */
    suspend fun fetchRemoteWallpapers(
        page: Int = 1,
        searchQuery: String? = null
    ): Result<List<WallpaperItem>> = withContext(Dispatchers.IO) {
        val cleanQuery = searchQuery?.trim()?.takeIf { it.isNotBlank() }

        // Strategy 1: WordPress REST Media API (/wp-json/wp/v2/media)
        val wpResult = runCatching {
            val response = apiService.getWordPressMedia(
                perPage = 36,
                page = page,
                search = cleanQuery
            )
            if (response.isSuccessful) {
                val body = response.body().orEmpty()
                mapWordPressMedia(body)
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        if (wpResult.isNotEmpty()) {
            return@withContext Result.success(wpResult)
        }

        // Strategy 2: Structured JSON feed endpoints (/api/wallpapers or /wallpapers.json)
        if (page == 1 && cleanQuery == null) {
            val jsonCandidates = listOf(
                "${NetworkModule.BASE_URL}api/wallpapers",
                "${NetworkModule.BASE_URL}wallpapers.json",
                "${NetworkModule.BASE_URL}api/images"
            )
            for (candidate in jsonCandidates) {
                val parsed = runCatching {
                    val response = apiService.getJsonFeed(candidate)
                    if (response.isSuccessful) {
                        val contentType = response.headers()["Content-Type"].orEmpty()
                        val raw = response.body()?.string().orEmpty().trim()
                        if (contentType.contains("json", ignoreCase = true) ||
                            raw.startsWith("{") || raw.startsWith("[")
                        ) {
                            parseGenericJsonFeed(raw)
                        } else {
                            emptyList()
                        }
                    } else {
                        emptyList()
                    }
                }.getOrDefault(emptyList())
                if (parsed.isNotEmpty()) {
                    return@withContext Result.success(parsed)
                }
            }
        }

        // Strategy 3: HTML gallery page via Retrofit (root page, paginated path, or search query)
        try {
            val pageUrl = when {
                cleanQuery != null -> {
                    val encoded = URLEncoder.encode(cleanQuery, "UTF-8")
                    if (page <= 1) "${NetworkModule.BASE_URL}?s=$encoded"
                    else "${NetworkModule.BASE_URL}page/$page/?s=$encoded"
                }
                page <= 1 -> NetworkModule.BASE_URL
                else -> "${NetworkModule.BASE_URL}page/$page/"
            }

            val response = apiService.getGalleryPage(pageUrl)
            if (!response.isSuccessful) {
                if (page > 1) return@withContext Result.success(emptyList())
                return@withContext Result.failure(
                    IOException("Server returned HTTP ${response.code()} from cutepics.24x7.hk")
                )
            }

            val html = response.body()?.string().orEmpty()
            val extracted = CutePicsHtmlParser.parseHtml(html, pageUrl)
            Result.success(extracted)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun saveWallpaperOffline(
        item: WallpaperItem,
        includeInScreensaver: Boolean = true
    ): Result<WallpaperItem> = runCatching {
        val existing = savedDao.getById(item.id)
        val saveResult = storageHelper.saveOfflineToVault(item)
        val entity = SavedWallpaperEntity(
            id = item.id,
            title = item.title,
            category = item.category,
            remoteUrl = item.imageUrl,
            thumbnailUrl = item.thumbnailUrl,
            localFilePath = saveResult.localFilePath,
            mediaStoreUri = existing?.mediaStoreUri ?: item.mediaStoreUri,
            width = saveResult.width,
            height = saveResult.height,
            fileSizeBytes = saveResult.fileSizeBytes,
            savedAt = existing?.savedAt ?: System.currentTimeMillis(),
            isFavorite = existing?.isFavorite ?: item.isFavorite,
            isScreensaverIncluded = existing?.isScreensaverIncluded ?: includeInScreensaver,
            isImportedLocal = existing?.isImportedLocal ?: item.isImportedLocal
        )
        savedDao.upsert(entity)
        entity.toDomain()
    }

    suspend fun importLocalPhoto(uri: Uri): Result<WallpaperItem> = runCatching {
        val (id, saveResult) = storageHelper.importFromPhotoPicker(uri)
        val entity = SavedWallpaperEntity(
            id = id,
            title = "Imported Photo",
            category = "My Photos",
            remoteUrl = "",
            thumbnailUrl = "",
            localFilePath = saveResult.localFilePath,
            width = saveResult.width,
            height = saveResult.height,
            fileSizeBytes = saveResult.fileSizeBytes,
            savedAt = System.currentTimeMillis(),
            isFavorite = false,
            isScreensaverIncluded = true,
            isImportedLocal = true
        )
        savedDao.upsert(entity)
        entity.toDomain()
    }

    suspend fun downloadToDeviceGallery(item: WallpaperItem): Result<Uri> = runCatching {
        // Also ensure it is saved offline in the vault so the user has seamless offline access
        val offlineItem = if (!item.isSavedOffline) {
            saveWallpaperOffline(item).getOrDefault(item)
        } else {
            item
        }
        val galleryUri = storageHelper.exportToDeviceGallery(offlineItem)
        savedDao.updateMediaStoreUri(offlineItem.id, galleryUri.toString())
        galleryUri
    }

    suspend fun applyAsWallpaper(
        item: WallpaperItem,
        target: WallpaperApplyTarget
    ): Result<Unit> = runCatching {
        wallpaperApplier.applyWallpaper(item, target)
    }

    suspend fun buildSystemCropIntent(item: WallpaperItem) = runCatching {
        wallpaperApplier.buildSystemCropIntent(item)
    }

    suspend fun getShareableUri(item: WallpaperItem): Result<Uri> = runCatching {
        storageHelper.getShareableUri(item)
    }

    suspend fun toggleFavorite(item: WallpaperItem): Result<Boolean> = runCatching {
        val existing = savedDao.getById(item.id)
        if (existing != null) {
            val newState = !existing.isFavorite
            savedDao.updateFavorite(item.id, newState)
            newState
        } else {
            // Save offline automatically when favoriting so favorites are always available offline
            val saved = saveWallpaperOffline(item, includeInScreensaver = true).getOrThrow()
            savedDao.updateFavorite(saved.id, true)
            true
        }
    }

    suspend fun toggleScreensaverInclusion(item: WallpaperItem): Result<Boolean> = runCatching {
        val existing = savedDao.getById(item.id)
        if (existing != null) {
            val newState = !existing.isScreensaverIncluded
            savedDao.updateScreensaverIncluded(item.id, newState)
            newState
        } else {
            // DreamService runs offline, so adding to screensaver saves the image locally first
            val saved = saveWallpaperOffline(item, includeInScreensaver = true).getOrThrow()
            savedDao.updateScreensaverIncluded(saved.id, true)
            true
        }
    }

    suspend fun removeOfflineWallpaper(item: WallpaperItem): Result<Unit> = runCatching {
        val existing = savedDao.getById(item.id)
        storageHelper.deleteOfflineFile(existing?.localFilePath ?: item.localFilePath)
        savedDao.deleteById(item.id)
    }

    suspend fun updateScreensaverInterval(seconds: Int) {
        screensaverPreferences.setIntervalSeconds(seconds)
    }

    suspend fun updateScreensaverShowClock(show: Boolean) {
        screensaverPreferences.setShowClock(show)
    }

    suspend fun updateScreensaverShuffle(shuffle: Boolean) {
        screensaverPreferences.setShuffle(shuffle)
    }

    suspend fun clearImageCache() {
        storageHelper.clearGlideCaches()
    }

    /**
     * Verifies every saved Room record still has its corresponding offline image file on disk
     * and cleans up orphaned metadata rows if any file was manually deleted.
     */
    suspend fun verifyOfflineVaultIntegrity(): Int = withContext(Dispatchers.IO) {
        val allSaved = savedDao.getAllSavedOnce()
        var validCount = 0
        for (entity in allSaved) {
            val file = java.io.File(entity.localFilePath)
            if (file.exists() && file.length() > 0L) {
                validCount++
            } else {
                savedDao.deleteById(entity.id)
            }
        }
        validCount
    }

    private fun mapWordPressMedia(list: List<WpMediaDto>): List<WallpaperItem> {
        return list.mapNotNull { dto ->
            val rawFull = dto.sourceUrl ?: return@mapNotNull null
            if (dto.mimeType != null && !dto.mimeType.startsWith("image/", ignoreCase = true)) {
                return@mapNotNull null
            }
            val fullUrl = CutePicsHtmlParser.resolveHttpsUrl(rawFull) ?: return@mapNotNull null
            val thumbRaw = dto.mediaDetails?.sizes?.get("medium_large")?.sourceUrl
                ?: dto.mediaDetails?.sizes?.get("large")?.sourceUrl
                ?: dto.mediaDetails?.sizes?.get("medium")?.sourceUrl
                ?: rawFull
            val thumbUrl = CutePicsHtmlParser.resolveHttpsUrl(thumbRaw) ?: fullUrl
            val rawTitle = dto.title?.rendered
                ?.takeIf { it.isNotBlank() }
                ?: dto.altText?.takeIf { it.isNotBlank() }
                ?: CutePicsHtmlParser.inferTitleFromUrl(fullUrl)
            val cleanTitle = CutePicsHtmlParser.decodeHtmlEntities(rawTitle)

            WallpaperItem(
                id = "wp_${dto.id}",
                title = cleanTitle.ifBlank { "CutePics Wallpaper" },
                category = CutePicsHtmlParser.inferCategoryFromUrl(fullUrl, cleanTitle),
                imageUrl = fullUrl,
                thumbnailUrl = thumbUrl,
                width = dto.mediaDetails?.width ?: 0,
                height = dto.mediaDetails?.height ?: 0,
                sourcePageUrl = dto.link ?: NetworkModule.BASE_URL
            )
        }
    }

    private fun parseGenericJsonFeed(rawJson: String): List<WallpaperItem> {
        val moshi = NetworkModule.moshi
        val dtos: List<GenericWallpaperDto> = if (rawJson.startsWith("[")) {
            val listType = Types.newParameterizedType(List::class.java, GenericWallpaperDto::class.java)
            moshi.adapter<List<GenericWallpaperDto>>(listType).fromJson(rawJson).orEmpty()
        } else {
            val wrapper = moshi.adapter(GenericWallpaperResponseDto::class.java).fromJson(rawJson)
            wrapper?.wallpapers
                ?: wrapper?.images
                ?: wrapper?.data
                ?: wrapper?.items
                ?: emptyList()
        }

        return dtos.mapNotNull { dto ->
            val rawUrl = dto.imageUrl ?: dto.url ?: dto.image ?: dto.src ?: return@mapNotNull null
            val fullUrl = CutePicsHtmlParser.resolveHttpsUrl(rawUrl) ?: return@mapNotNull null
            val thumbUrl = (dto.thumbnail ?: dto.thumbUrl)?.let {
                CutePicsHtmlParser.resolveHttpsUrl(it)
            } ?: fullUrl
            val title = (dto.title ?: dto.name)?.takeIf { it.isNotBlank() }
                ?: CutePicsHtmlParser.inferTitleFromUrl(fullUrl)
            val category = (dto.category ?: dto.tag)?.takeIf { it.isNotBlank() }
                ?: CutePicsHtmlParser.inferCategoryFromUrl(fullUrl, title)

            WallpaperItem(
                id = dto.id?.takeIf { it.isNotBlank() } ?: CutePicsHtmlParser.stableId(fullUrl),
                title = CutePicsHtmlParser.decodeHtmlEntities(title),
                category = category,
                imageUrl = fullUrl,
                thumbnailUrl = thumbUrl,
                width = dto.width ?: 0,
                height = dto.height ?: 0,
                sourcePageUrl = NetworkModule.BASE_URL
            )
        }
    }
}
