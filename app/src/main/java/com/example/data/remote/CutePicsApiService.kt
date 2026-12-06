package com.example.data.remote

import okhttp3.ResponseBody
import retrofit2.Response
import retrofit2.http.GET
import retrofit2.http.Query
import retrofit2.http.Url

interface CutePicsApiService {

    /**
     * WordPress REST Posts API with embedded featured media and categories so every image
     * inside each post's HTML content and featured image can be extracted.
     */
    @GET("wp-json/wp/v2/posts")
    suspend fun getWordPressPosts(
        @Query("per_page") perPage: Int = 20,
        @Query("page") page: Int = 1,
        @Query("_embed") embed: Int = 1,
        @Query("search") search: String? = null
    ): Response<List<WpPostDto>>

    /**
     * Standard WordPress media JSON endpoint as a secondary media source.
     */
    @GET("wp-json/wp/v2/media")
    suspend fun getWordPressMedia(
        @Query("per_page") perPage: Int = 36,
        @Query("page") page: Int = 1,
        @Query("media_type") mediaType: String = "image",
        @Query("search") search: String? = null
    ): Response<List<WpMediaDto>>

    /**
     * Blogger / Blogspot JSON posts feed (returns full post HTML bodies in a single request).
     */
    @GET("feeds/posts/default")
    suspend fun getBloggerPostsFeed(
        @Query("alt") alt: String = "json",
        @Query("max-results") maxResults: Int = 25,
        @Query("start-index") startIndex: Int = 1,
        @Query("q") query: String? = null
    ): Response<BloggerFeedEnvelopeDto>

    /**
     * Common structured wallpaper JSON feed endpoint if provided by the server.
     */
    @GET
    suspend fun getJsonFeed(@Url url: String): Response<ResponseBody>

    /**
     * Fetches HTML gallery index pages or individual post pages from https://cutepics.24x7.hk/
     * so every image inside posts can be reliably discovered.
     */
    @GET
    suspend fun getGalleryPage(@Url url: String): Response<ResponseBody>
}
