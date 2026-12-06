package com.example.data

import android.annotation.SuppressLint
import android.content.Context
import android.util.Log
import com.bumptech.glide.Glide
import com.bumptech.glide.GlideBuilder
import com.bumptech.glide.integration.okhttp3.OkHttpUrlLoader
import com.bumptech.glide.load.DecodeFormat
import com.bumptech.glide.load.engine.DiskCacheStrategy
import com.bumptech.glide.load.engine.bitmap_recycle.LruBitmapPool
import com.bumptech.glide.load.engine.cache.InternalCacheDiskCacheFactory
import com.bumptech.glide.load.engine.cache.LruResourceCache
import com.bumptech.glide.load.engine.cache.MemorySizeCalculator
import com.bumptech.glide.load.model.GlideUrl
import com.bumptech.glide.request.RequestOptions
import com.example.BuildConfig
import com.example.data.remote.NetworkModule
import com.example.model.ImageQuality
import com.example.model.WallpaperItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.InputStream

/**
 * Configures Glide with an advanced multi-tier memory + disk caching pipeline with
 * configurable Storage Quota Caps (50/100/250/500 MB) and automatic LRU pruning.
 */
object GlideCacheConfig {

    const val DISK_CACHE_DIR_NAME = "glide_image_cache"
    const val MAX_DISK_CACHE_SIZE_BYTES = 500L * 1024L * 1024L // Up to 500 MB configurable cap

    @Volatile
    private var isInitialized = false

    @SuppressLint("VisibleForTests")
    fun initialize(context: Context) {
        if (isInitialized) return
        synchronized(this) {
            if (isInitialized) return

            val appContext = context.applicationContext
            val calculator = MemorySizeCalculator.Builder(appContext)
                .setMemoryCacheScreens(3f)
                .setBitmapPoolScreens(3f)
                .build()

            val defaultOptions = RequestOptions()
                .diskCacheStrategy(DiskCacheStrategy.ALL)
                .format(DecodeFormat.PREFER_ARGB_8888)
                .skipMemoryCache(false)

            val builder = GlideBuilder()
                .setMemoryCache(LruResourceCache(calculator.memoryCacheSize.toLong()))
                .setBitmapPool(LruBitmapPool(calculator.bitmapPoolSize.toLong()))
                .setDiskCache(
                    InternalCacheDiskCacheFactory(
                        appContext,
                        DISK_CACHE_DIR_NAME,
                        MAX_DISK_CACHE_SIZE_BYTES
                    )
                )
                .setDefaultRequestOptions(defaultOptions)
                .setLogLevel(if (BuildConfig.DEBUG) Log.WARN else Log.ERROR)

            runCatching {
                Glide.init(appContext, builder)
                Glide.get(appContext).registry.replace(
                    GlideUrl::class.java,
                    InputStream::class.java,
                    OkHttpUrlLoader.Factory(NetworkModule.glideOkHttpClient)
                )
            }

            isInitialized = true
        }
    }

    /**
     * Pre-warms Glide's disk cache with gallery thumbnails in the background.
     */
    fun prefetchGalleryThumbnails(
        context: Context,
        items: List<WallpaperItem>,
        quality: ImageQuality = ImageQuality.FHD_1080P,
        maxCount: Int = 24
    ) {
        if (!NetworkModule.isNetworkAvailable()) return
        val appContext = context.applicationContext
        val requestManager = Glide.with(appContext)
        val thumbW = (quality.maxWidth / 2).coerceIn(360, 720)
        val thumbH = (quality.maxHeight / 2).coerceIn(540, 1080)

        items.take(maxCount).forEach { item ->
            val model = item.preferredThumbnailModel()
            if (model is String && model.startsWith("https://")) {
                requestManager
                    .load(model)
                    .diskCacheStrategy(DiskCacheStrategy.ALL)
                    .format(DecodeFormat.PREFER_RGB_565)
                    .preload(thumbW, thumbH)
            }
        }
    }

    /**
     * Pre-caches an entire album's full-resolution and thumbnail assets into Glide disk cache
     * for zero-cellular-data offline browsing, then enforces the user's LRU quota cap.
     */
    suspend fun preCacheAlbum(
        context: Context,
        items: List<WallpaperItem>,
        quality: ImageQuality,
        quotaMb: Int
    ): Int = withContext(Dispatchers.IO) {
        if (!NetworkModule.isNetworkAvailable()) return@withContext 0
        val appContext = context.applicationContext
        var cachedCount = 0
        items.take(36).forEach { item ->
            val url = item.imageUrl
            if (url.startsWith("https://")) {
                runCatching {
                    Glide.with(appContext)
                        .load(url)
                        .diskCacheStrategy(DiskCacheStrategy.ALL)
                        .submit(quality.maxWidth, quality.maxHeight)
                        .get()
                    cachedCount++
                }
            }
        }
        enforceLruQuota(appContext, quotaMb)
        cachedCount
    }

    /**
     * Automatic LRU (Least Recently Used) pruning of Glide's disk cache whenever total size
     * exceeds the user's configured storage quota cap (50/100/250/500 MB).
     */
    suspend fun enforceLruQuota(context: Context, quotaMb: Int): Long = withContext(Dispatchers.IO) {
        val dir = File(context.applicationContext.cacheDir, DISK_CACHE_DIR_NAME)
        if (!dir.exists()) return@withContext 0L
        val limitBytes = quotaMb.coerceIn(50, 500).toLong() * 1024L * 1024L
        val files = dir.walkTopDown()
            .filter { it.isFile && !it.name.equals("journal", ignoreCase = true) }
            .sortedBy { it.lastModified() }
            .toList()

        var totalBytes = files.sumOf { it.length() }
        if (totalBytes <= limitBytes) return@withContext totalBytes

        for (file in files) {
            if (totalBytes <= limitBytes) break
            val len = file.length()
            if (file.delete()) {
                totalBytes -= len
            }
        }
        totalBytes.coerceAtLeast(0L)
    }

    suspend fun computeDiskCacheBytes(context: Context): Long = withContext(Dispatchers.IO) {
        val dir = File(context.applicationContext.cacheDir, DISK_CACHE_DIR_NAME)
        if (!dir.exists()) return@withContext 0L
        dir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
    }
}
