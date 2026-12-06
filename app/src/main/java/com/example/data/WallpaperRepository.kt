package com.example.data

import android.content.Context
import android.net.Uri
import com.example.data.local.CachedGalleryDao
import com.example.data.local.CachedGalleryEntity
import com.example.data.local.SavedWallpaperDao
import com.example.data.local.SavedWallpaperEntity
import com.example.data.local.ScreensaverPreferences
import com.example.data.remote.BloggerEntryDto
import com.example.data.remote.CutePicsApiService
import com.example.data.remote.CutePicsHtmlParser
import com.example.data.remote.GenericWallpaperDto
import com.example.data.remote.GenericWallpaperResponseDto
import com.example.data.remote.NetworkModule
import com.example.data.remote.WpMediaDto
import com.example.data.remote.WpPostDto
import com.example.model.ImageQuality
import com.example.model.MaterialYouPalette
import com.example.model.ScreensaverConfig
import com.example.model.StudioSettings
import com.example.model.ThemeMode
import com.example.model.WallpaperApplyTarget
import com.example.model.WallpaperFilter
import com.example.model.WallpaperItem
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.net.URLEncoder

class WallpaperRepository(
    private val appContext: Context,
    private val apiService: CutePicsApiService,
    private val savedDao: SavedWallpaperDao,
    private val cachedGalleryDao: CachedGalleryDao,
    private val storageHelper: WallpaperStorageHelper,
    private val wallpaperApplier: WallpaperApplier,
    private val screensaverPreferences: ScreensaverPreferences
) {

    val savedWallpapersFlow: Flow<List<WallpaperItem>> =
        savedDao.observeAllSaved().map { entities -> entities.map { it.toDomain() } }

    val cachedGalleryFlow: Flow<List<WallpaperItem>> =
        cachedGalleryDao.observeCachedGallery().map { entities -> entities.map { it.toDomain() } }

    val screensaverConfigFlow: Flow<ScreensaverConfig> = screensaverPreferences.configFlow

    val themeModeFlow: Flow<ThemeMode> = screensaverPreferences.themeModeFlow

    val studioSettingsFlow: Flow<StudioSettings> = screensaverPreferences.studioSettingsFlow

    suspend fun getCachedGalleryOnce(): List<WallpaperItem> = withContext(Dispatchers.IO) {
        cachedGalleryDao.getCachedGalleryOnce().map { it.toDomain() }
    }

    suspend fun persistCachedGallery(
        items: List<WallpaperItem>,
        replace: Boolean,
        quality: ImageQuality = ImageQuality.FHD_1080P,
        quotaMb: Int = 250
    ) = withContext(Dispatchers.IO) {
        val now = System.currentTimeMillis()
        if (replace) {
            val entities = items.mapIndexed { idx, item ->
                CachedGalleryEntity.fromDomain(item, sortOrder = idx, cachedAt = now)
            }
            cachedGalleryDao.replaceAll(entities)
        } else {
            val existingCount = cachedGalleryDao.getCachedGalleryOnce().size
            val entities = items.mapIndexed { idx, item ->
                CachedGalleryEntity.fromDomain(item, sortOrder = existingCount + idx, cachedAt = now)
            }
            cachedGalleryDao.insertAll(entities)
        }
        GlideCacheConfig.prefetchGalleryThumbnails(appContext, items, quality = quality)
        GlideCacheConfig.enforceLruQuota(appContext, quotaMb)
    }

    suspend fun preCacheAlbum(
        items: List<WallpaperItem>,
        quality: ImageQuality,
        quotaMb: Int
    ): Int {
        return GlideCacheConfig.preCacheAlbum(appContext, items, quality, quotaMb)
    }

    suspend fun enforceCacheQuota(quotaMb: Int): Long {
        return GlideCacheConfig.enforceLruQuota(appContext, quotaMb)
    }

    suspend fun getGlideDiskCacheBytes(): Long {
        return GlideCacheConfig.computeDiskCacheBytes(appContext)
    }

    suspend fun extractMaterialYouPalette(item: WallpaperItem): MaterialYouPalette = withContext(Dispatchers.IO) {
        runCatching {
            val bitmap = storageHelper.loadBitmapForWallpaper(item, maxWidth = 360, maxHeight = 480)
            MaterialYouPaletteExtractor.extractPalette(bitmap)
        }.getOrDefault(MaterialYouPalette())
    }

    /**
     * Fetches ALL wallpaper images across posts from https://cutepics.24x7.hk/ via Retrofit:
     * 1. WordPress Posts API (_embed=1) -> extracts featured media + ALL images inside every post body
     * 2. Blogger Posts JSON Feed -> extracts ALL images inside every post entry
     * 3. WordPress Media API fallback -> extracts attached media library images
     * 4. Generic JSON Feed fallback -> extracts structured JSON wallpaper arrays
     * 5. HTML Index + Concurrent Post Crawling -> extracts index images AND crawls every linked post page
     */
    suspend fun fetchRemoteWallpapers(
        page: Int = 1,
        searchQuery: String? = null
    ): Result<List<WallpaperItem>> = withContext(Dispatchers.IO) {
        val cleanQuery = searchQuery?.trim()?.takeIf { it.isNotBlank() }

        // Strategy 1: WordPress Posts API (/wp-json/wp/v2/posts?_embed=1) — fetches ALL images from every post
        val wpPostsImages = runCatching {
            val response = apiService.getWordPressPosts(
                perPage = 20,
                page = page,
                embed = 1,
                search = cleanQuery
            )
            if (response.isSuccessful) {
                extractAllImagesFromWordPressPosts(response.body().orEmpty())
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        if (wpPostsImages.isNotEmpty()) {
            return@withContext Result.success(wpPostsImages)
        }

        // Strategy 2: Blogger / Blogspot JSON Posts Feed (/feeds/posts/default?alt=json)
        val bloggerPostImages = runCatching {
            val startIndex = ((page - 1) * 25) + 1
            val response = apiService.getBloggerPostsFeed(
                maxResults = 25,
                startIndex = startIndex,
                query = cleanQuery
            )
            if (response.isSuccessful) {
                extractAllImagesFromBloggerEntries(response.body()?.feed?.entry.orEmpty())
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        if (bloggerPostImages.isNotEmpty()) {
            return@withContext Result.success(bloggerPostImages)
        }

        // Strategy 3: WordPress REST Media API (/wp-json/wp/v2/media)
        val wpMediaImages = runCatching {
            val response = apiService.getWordPressMedia(
                perPage = 36,
                page = page,
                search = cleanQuery
            )
            if (response.isSuccessful) {
                mapWordPressMedia(response.body().orEmpty())
            } else {
                emptyList()
            }
        }.getOrDefault(emptyList())

        if (wpMediaImages.isNotEmpty()) {
            return@withContext Result.success(wpMediaImages)
        }

        // Strategy 4: Structured JSON feed endpoints (/api/wallpapers or /wallpapers.json)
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

        // Strategy 5: HTML Index Page + Concurrent Post Page Crawling to pull ALL images from every post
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

            val indexHtml = response.body()?.string().orEmpty()
            val indexImages = CutePicsHtmlParser.parseHtml(indexHtml, pageUrl)
            val postLinks = CutePicsHtmlParser.extractPostLinks(indexHtml, pageUrl, maxLinks = 12)

            val crawledPostImages = if (postLinks.isNotEmpty()) {
                crawlPostsConcurrently(postLinks)
            } else {
                emptyList()
            }

            // Prefer full-res images extracted from inside posts first, then include any unique index images
            val merged = deduplicateWallpapers(crawledPostImages + indexImages)
            Result.success(merged)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private suspend fun crawlPostsConcurrently(postUrls: List<String>): List<WallpaperItem> = coroutineScope {
        val semaphore = Semaphore(permits = 4)
        postUrls.map { postUrl ->
            async(Dispatchers.IO) {
                semaphore.withPermit {
                    runCatching {
                        val resp = apiService.getGalleryPage(postUrl)
                        if (!resp.isSuccessful) return@runCatching emptyList()
                        val postHtml = resp.body()?.string().orEmpty()
                        val postTitle = CutePicsHtmlParser.extractDocumentTitle(postHtml)
                        CutePicsHtmlParser.parseHtml(
                            html = postHtml,
                            pageUrl = postUrl,
                            postTitle = postTitle
                        )
                    }.getOrDefault(emptyList())
                }
            }
        }.awaitAll().flatten()
    }

    private fun extractAllImagesFromWordPressPosts(posts: List<WpPostDto>): List<WallpaperItem> {
        val combined = mutableListOf<WallpaperItem>()
        for (post in posts) {
            val postLink = post.link ?: NetworkModule.BASE_URL
            val postTitle = post.title?.rendered
                ?.let { CutePicsHtmlParser.decodeHtmlEntities(it) }
                ?.takeIf { it.isNotBlank() }
                ?: "CutePics Post #${post.id}"

            val postCategory = post.embedded?.terms
                ?.flatten()
                ?.firstOrNull { !it.name.isNullOrBlank() && !it.name.equals("Uncategorized", ignoreCase = true) }
                ?.name
                ?.let { CutePicsHtmlParser.decodeHtmlEntities(it) }

            // 1. Featured image attached to the post
            val featured = post.embedded?.featuredMedia.orEmpty().mapNotNull { media ->
                val rawFull = media.sourceUrl ?: return@mapNotNull null
                val fullUrl = CutePicsHtmlParser.resolveHttpsUrl(rawFull) ?: return@mapNotNull null
                val thumbRaw = media.mediaDetails?.sizes?.get("medium_large")?.sourceUrl
                    ?: media.mediaDetails?.sizes?.get("large")?.sourceUrl
                    ?: media.mediaDetails?.sizes?.get("medium")?.sourceUrl
                    ?: rawFull
                val thumbUrl = CutePicsHtmlParser.resolveHttpsUrl(thumbRaw) ?: fullUrl
                WallpaperItem(
                    id = CutePicsHtmlParser.stableId(fullUrl),
                    title = postTitle,
                    category = postCategory ?: CutePicsHtmlParser.inferCategoryFromUrl(fullUrl, postTitle),
                    imageUrl = fullUrl,
                    thumbnailUrl = thumbUrl,
                    width = media.mediaDetails?.width ?: 0,
                    height = media.mediaDetails?.height ?: 0,
                    sourcePageUrl = postLink
                )
            }
            combined.addAll(featured)

            // 2. ALL images inside post HTML content body (and excerpt fallback)
            val bodyHtml = post.content?.rendered.orEmpty() + "\n" + post.excerpt?.rendered.orEmpty()
            if (bodyHtml.isNotBlank()) {
                val bodyImages = CutePicsHtmlParser.parseHtml(
                    html = bodyHtml,
                    pageUrl = postLink,
                    postTitle = postTitle,
                    postCategory = postCategory
                )
                combined.addAll(bodyImages)
            }
        }
        return deduplicateWallpapers(combined)
    }

    private fun extractAllImagesFromBloggerEntries(entries: List<BloggerEntryDto>): List<WallpaperItem> {
        val combined = mutableListOf<WallpaperItem>()
        for (entry in entries) {
            val postTitle = entry.title?.text
                ?.let { CutePicsHtmlParser.decodeHtmlEntities(it) }
                ?.takeIf { it.isNotBlank() }
            val postCategory = entry.category?.firstOrNull { !it.term.isNullOrBlank() }?.term
            val postLink = entry.link?.firstOrNull { it.rel == "alternate" }?.href ?: NetworkModule.BASE_URL
            val bodyHtml = entry.content?.text.orEmpty() + "\n" + entry.summary?.text.orEmpty()
            if (bodyHtml.isNotBlank()) {
                combined.addAll(
                    CutePicsHtmlParser.parseHtml(
                        html = bodyHtml,
                        pageUrl = postLink,
                        postTitle = postTitle,
                        postCategory = postCategory
                    )
                )
            }
        }
        return deduplicateWallpapers(combined)
    }

    private fun deduplicateWallpapers(items: List<WallpaperItem>): List<WallpaperItem> {
        val seen = LinkedHashSet<String>()
        return items.filter { item ->
            val normalizedKey = item.imageUrl.substringBefore("?").lowercase()
            seen.add(normalizedKey)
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
        target: WallpaperApplyTarget,
        filter: WallpaperFilter = WallpaperFilter.NORMAL,
        dualScreenIconBlur: Boolean = false,
        quality: ImageQuality = ImageQuality.ULTRA_HD
    ): Result<Unit> = runCatching {
        wallpaperApplier.applyWallpaper(
            item = item,
            target = target,
            filter = filter,
            dualScreenIconBlur = dualScreenIconBlur,
            quality = quality
        )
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

    suspend fun updateThemeMode(mode: ThemeMode) {
        screensaverPreferences.setThemeMode(mode)
    }

    suspend fun updateStorageQuotaMb(quotaMb: Int): Long {
        screensaverPreferences.setStorageQuotaMb(quotaMb)
        return GlideCacheConfig.enforceLruQuota(appContext, quotaMb)
    }

    suspend fun updateImageQuality(quality: ImageQuality) {
        screensaverPreferences.setImageQuality(quality)
    }

    suspend fun updateSlideshowSpeedSeconds(seconds: Int) {
        screensaverPreferences.setSlideshowSpeedSeconds(seconds)
    }

    /**
     * Exports all bookmarked/saved remote wallpapers as a portable .json backup via SAF.
     */
    suspend fun exportFavoritesToJson(targetUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val saved = savedDao.getAllSavedOnce()
                .filter { it.remoteUrl.startsWith("https://") }
            val dto = FavoritesBackupDto(
                version = 1,
                exportedAt = System.currentTimeMillis(),
                items = saved.map {
                    FavoriteBackupItemDto(
                        id = it.id,
                        title = it.title,
                        category = it.category,
                        imageUrl = it.remoteUrl,
                        thumbnailUrl = it.thumbnailUrl.ifBlank { it.remoteUrl },
                        isFavorite = it.isFavorite,
                        isScreensaverIncluded = it.isScreensaverIncluded
                    )
                }
            )
            val json = NetworkModule.moshi.adapter(FavoritesBackupDto::class.java)
                .indent("  ")
                .toJson(dto)

            appContext.contentResolver.openOutputStream(targetUri)?.bufferedWriter()?.use { writer ->
                writer.write(json)
            } ?: error("Unable to open backup destination")
            dto.items.size
        }
    }

    /**
     * Restores bookmarked wallpapers from a .json backup file, downloading each into the offline vault.
     */
    suspend fun importFavoritesFromJson(sourceUri: Uri): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val rawJson = appContext.contentResolver.openInputStream(sourceUri)
                ?.bufferedReader()?.use { it.readText() }
                ?: error("Unable to read backup file")
            val parsed = NetworkModule.moshi.adapter(FavoritesBackupDto::class.java).fromJson(rawJson)
                ?: error("Invalid favorites backup JSON")

            var restored = 0
            for (entry in parsed.items) {
                val safeUrl = CutePicsHtmlParser.resolveHttpsUrl(entry.imageUrl) ?: continue
                val safeThumb = CutePicsHtmlParser.resolveHttpsUrl(entry.thumbnailUrl) ?: safeUrl
                val item = WallpaperItem(
                    id = entry.id.ifBlank { CutePicsHtmlParser.stableId(safeUrl) },
                    title = entry.title.ifBlank { "Restored Wallpaper" },
                    category = entry.category.ifBlank { "Featured" },
                    imageUrl = safeUrl,
                    thumbnailUrl = safeThumb,
                    isFavorite = entry.isFavorite,
                    isScreensaverIncluded = entry.isScreensaverIncluded
                )
                saveWallpaperOffline(item, includeInScreensaver = entry.isScreensaverIncluded)
                    .onSuccess { saved ->
                        if (entry.isFavorite) {
                            savedDao.updateFavorite(saved.id, true)
                        }
                        restored++
                    }
            }
            restored
        }
    }

    suspend fun clearImageCache() {
        storageHelper.clearGlideCaches()
    }

    suspend fun verifyOfflineVaultIntegrity(): Int = withContext(Dispatchers.IO) {
        val allSaved = savedDao.getAllSavedOnce()
        var validCount = 0
        for (entity in allSaved) {
            val file = File(entity.localFilePath)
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
                id = CutePicsHtmlParser.stableId(fullUrl),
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
