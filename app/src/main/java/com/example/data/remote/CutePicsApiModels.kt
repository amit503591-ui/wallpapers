package com.example.data.remote

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class WpPostDto(
    val id: Long,
    val link: String? = null,
    val title: WpRenderedDto? = null,
    val content: WpRenderedDto? = null,
    val excerpt: WpRenderedDto? = null,
    @Json(name = "_embedded") val embedded: WpEmbeddedDto? = null
)

@JsonClass(generateAdapter = true)
data class WpEmbeddedDto(
    @Json(name = "wp:featuredmedia") val featuredMedia: List<WpMediaDto>? = null,
    @Json(name = "wp:term") val terms: List<List<WpTermDto>>? = null
)

@JsonClass(generateAdapter = true)
data class WpTermDto(
    val id: Long? = null,
    val name: String? = null,
    val taxonomy: String? = null
)

@JsonClass(generateAdapter = true)
data class WpMediaDto(
    val id: Long = 0L,
    @Json(name = "source_url") val sourceUrl: String? = null,
    @Json(name = "mime_type") val mimeType: String? = null,
    @Json(name = "alt_text") val altText: String? = null,
    val link: String? = null,
    val title: WpRenderedDto? = null,
    @Json(name = "media_details") val mediaDetails: WpMediaDetailsDto? = null
)

@JsonClass(generateAdapter = true)
data class WpRenderedDto(
    val rendered: String? = null
)

@JsonClass(generateAdapter = true)
data class WpMediaDetailsDto(
    val width: Int? = null,
    val height: Int? = null,
    val sizes: Map<String, WpMediaSizeDto>? = null
)

@JsonClass(generateAdapter = true)
data class WpMediaSizeDto(
    @Json(name = "source_url") val sourceUrl: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

@JsonClass(generateAdapter = true)
data class BloggerFeedEnvelopeDto(
    val feed: BloggerFeedDto? = null
)

@JsonClass(generateAdapter = true)
data class BloggerFeedDto(
    val entry: List<BloggerEntryDto>? = null
)

@JsonClass(generateAdapter = true)
data class BloggerEntryDto(
    val id: BloggerTextDto? = null,
    val title: BloggerTextDto? = null,
    val content: BloggerTextDto? = null,
    val summary: BloggerTextDto? = null,
    val category: List<BloggerCategoryDto>? = null,
    val link: List<BloggerLinkDto>? = null
)

@JsonClass(generateAdapter = true)
data class BloggerTextDto(
    @Json(name = "\$t") val text: String? = null
)

@JsonClass(generateAdapter = true)
data class BloggerCategoryDto(
    val term: String? = null
)

@JsonClass(generateAdapter = true)
data class BloggerLinkDto(
    val rel: String? = null,
    val href: String? = null
)

@JsonClass(generateAdapter = true)
data class GenericWallpaperDto(
    val id: String? = null,
    val title: String? = null,
    val name: String? = null,
    val category: String? = null,
    val tag: String? = null,
    val url: String? = null,
    @Json(name = "image_url") val imageUrl: String? = null,
    val image: String? = null,
    val src: String? = null,
    val thumbnail: String? = null,
    @Json(name = "thumb_url") val thumbUrl: String? = null,
    val width: Int? = null,
    val height: Int? = null
)

@JsonClass(generateAdapter = true)
data class GenericWallpaperResponseDto(
    val wallpapers: List<GenericWallpaperDto>? = null,
    val images: List<GenericWallpaperDto>? = null,
    val data: List<GenericWallpaperDto>? = null,
    val items: List<GenericWallpaperDto>? = null
)
