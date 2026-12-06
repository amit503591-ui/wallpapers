package com.example.data.remote

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.BuildConfig
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import okhttp3.Cache
import okhttp3.CacheControl
import okhttp3.OkHttpClient
import okhttp3.logging.HttpLoggingInterceptor
import retrofit2.Retrofit
import retrofit2.converter.moshi.MoshiConverterFactory
import java.io.File
import java.util.concurrent.TimeUnit

object NetworkModule {

    const val BASE_URL = "https://cutepics.24x7.hk/"
    private const val HTTP_CACHE_SIZE_BYTES = 25L * 1024L * 1024L // 25 MB HTTP disk cache

    @Volatile
    private var appContext: Context? = null

    fun initialize(context: Context) {
        appContext = context.applicationContext
    }

    val moshi: Moshi by lazy {
        Moshi.Builder()
            .addLast(KotlinJsonAdapterFactory())
            .build()
    }

    val okHttpClient: OkHttpClient by lazy {
        val builder = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(25, TimeUnit.SECONDS)
            .writeTimeout(20, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                var request = chain.request().newBuilder()
                    .header("User-Agent", "CutePicsWalls-Android/1.0 (HTTPS)")
                    .header("Accept", "application/json, text/html;q=0.9, */*;q=0.8")
                    .build()

                // When offline, serve cached responses up to 30 days stale
                if (!isNetworkAvailable()) {
                    val offlineCacheControl = CacheControl.Builder()
                        .onlyIfCached()
                        .maxStale(30, TimeUnit.DAYS)
                        .build()
                    request = request.newBuilder()
                        .cacheControl(offlineCacheControl)
                        .build()
                }
                chain.proceed(request)
            }
            .addNetworkInterceptor { chain ->
                val response = chain.proceed(chain.request())
                // Ensure responses from gallery endpoints can be cached cleanly by OkHttp
                if (response.header("Cache-Control").isNullOrBlank()) {
                    response.newBuilder()
                        .header("Cache-Control", "public, max-age=300")
                        .build()
                } else {
                    response
                }
            }

        appContext?.let { ctx ->
            val cacheDir = File(ctx.cacheDir, "http_cache")
            builder.cache(Cache(cacheDir, HTTP_CACHE_SIZE_BYTES))
        }

        if (BuildConfig.DEBUG) {
            val logging = HttpLoggingInterceptor().apply {
                level = HttpLoggingInterceptor.Level.BASIC
            }
            builder.addInterceptor(logging)
        }

        builder.build()
    }

    /**
     * Dedicated OkHttpClient tuned for Glide image streaming (HTTP/2 connection pooling,
     * generous read timeout, no body logging overhead).
     */
    val glideOkHttpClient: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(30, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .addInterceptor { chain ->
                val request = chain.request().newBuilder()
                    .header("User-Agent", "CutePicsWalls-Android/1.0 (HTTPS)")
                    .build()
                chain.proceed(request)
            }
            .build()
    }

    val apiService: CutePicsApiService by lazy {
        Retrofit.Builder()
            .baseUrl(BASE_URL)
            .client(okHttpClient)
            .addConverterFactory(MoshiConverterFactory.create(moshi))
            .build()
            .create(CutePicsApiService::class.java)
    }

    fun isNetworkAvailable(): Boolean {
        val ctx = appContext ?: return true
        val cm = ctx.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val activeNetwork = cm.activeNetwork ?: return false
        val capabilities = cm.getNetworkCapabilities(activeNetwork) ?: return false
        return capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }
}
