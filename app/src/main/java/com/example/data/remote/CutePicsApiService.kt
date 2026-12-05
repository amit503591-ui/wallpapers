package com.example.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

interface CutePicsApiService {

    /**
     * Standard WordPress media JSON endpoint (supported by WP-backed gallery sites).
     */
    @GET("wp-json/wp/v2/media")
    suspend fun getWordPressMedia(
        @Query("per_page") perPage: Int = 36,
        @Query("page") page: Int = 1,
        @Query("media_type") mediaType: String = "image",
        @Query("search") search: String? = null
    ): Response<List<WpMediaDto>>

    /**
     * Common structured wallpaper JSON feed endpoint if provided by the server.
     */
    @GET
    suspend fun getJsonFeed(@Url url: String): Response<ResponseBody>

    /**
     * Fetches HTML gallery or paginated index pages from https://cutepics.24x7.hk/
     * so images embedded in gallery markup can be reliably discovered.
     */
    @GET
    suspend fun getGalleryPage(@Url url: String): Response<ResponseBody>
}
