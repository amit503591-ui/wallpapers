package com.example

import com.example.data.remote.CutePicsHtmlParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CutePicsHtmlParserTest {

    @Test
    fun parseHtml_extractsHttpsWallpapersAndFiltersIcons() {
        val sampleHtml = """
            <html>
              <body>
                <img src="/assets/favicon.png" width="32" height="32" alt="logo" />
                <img data-original="/uploads/pastel-kitten-dream.jpg" src="/uploads/thumb-kitten.jpg" alt="Pastel Kitten Dream" width="1080" height="1920" />
                <a href="http://cutepics.24x7.hk/wallpapers/sunset-mountain.webp">Download</a>
              </body>
            </html>
        """.trimIndent()

        val items = CutePicsHtmlParser.parseHtml(sampleHtml, "https://cutepics.24x7.hk/")

        assertEquals(2, items.size)
        assertTrue(items.all { it.imageUrl.startsWith("https://") })
        assertTrue(items.any { it.title == "Pastel Kitten Dream" && it.category == "Cute Pets" })
        assertTrue(items.any { it.imageUrl == "https://cutepics.24x7.hk/wallpapers/sunset-mountain.webp" })
    }

    @Test
    fun parseHtml_extractsAllImagesFromMultiImagePostBody() {
        val postBody = """
            <figure><img src="https://cutepics.24x7.hk/wp-content/uploads/2026/01/pack-1.jpg" /></figure>
            <figure><img data-lazy-src="https://cutepics.24x7.hk/wp-content/uploads/2026/01/pack-2.png" /></figure>
            <figure><a href="https://cutepics.24x7.hk/wp-content/uploads/2026/01/pack-3.webp">Full</a></figure>
        """.trimIndent()

        val items = CutePicsHtmlParser.parseHtml(
            html = postBody,
            pageUrl = "https://cutepics.24x7.hk/cute-pastel-pack/",
            postTitle = "Cute Pastel Pack",
            postCategory = "Aesthetic"
        )

        assertEquals(3, items.size)
        assertTrue(items.all { it.category == "Aesthetic" })
        assertTrue(items.all { it.sourcePageUrl == "https://cutepics.24x7.hk/cute-pastel-pack/" })
    }

    @Test
    fun extractPostLinks_collectsSameHostPostsAndSkipsArchivePaths() {
        val indexHtml = """
            <html>
              <body>
                <a href="https://cutepics.24x7.hk/">Home</a>
                <a href="https://cutepics.24x7.hk/category/nature/">Nature</a>
                <a href="https://cutepics.24x7.hk/2026/01/cute-kittens-pack/">Cute Kittens</a>
                <a href="/2026/01/midnight-sky-walls/">Midnight Sky</a>
                <a href="https://external-site.example.com/post-1/">External</a>
              </body>
            </html>
        """.trimIndent()

        val postLinks = CutePicsHtmlParser.extractPostLinks(indexHtml, "https://cutepics.24x7.hk/")

        assertEquals(2, postLinks.size)
        assertTrue(postLinks.contains("https://cutepics.24x7.hk/2026/01/cute-kittens-pack"))
        assertTrue(postLinks.contains("https://cutepics.24x7.hk/2026/01/midnight-sky-walls"))
    }
}
