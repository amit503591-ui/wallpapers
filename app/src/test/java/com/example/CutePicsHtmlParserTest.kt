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
}
