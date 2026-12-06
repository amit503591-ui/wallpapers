package com.example.data.remote

import com.example.model.WallpaperItem
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

/**
 * Extracts valid HTTPS wallpaper image URLs, post links, titles, and categories from HTML
 * gallery indexes and post bodies returned by https://cutepics.24x7.hk/.
 */
object CutePicsHtmlParser {

    private const val BASE_URL = "https://cutepics.24x7.hk/"

    private val imgTagRegex = Regex(
        pattern = """<img\b[^>]*>""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val anchorImageRegex = Regex(
        pattern = """<a\b[^>]*href\s*=\s*["']([^"']+\.(?:jpg|jpeg|png|webp)(?:\?[^"']*)?)["'][^>]*>""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val anchorHrefRegex = Regex(
        pattern = """<a\b[^>]*href\s*=\s*["']([^"'#]+)["'][^>]*>""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val h1Regex = Regex(
        pattern = """<h1\b[^>]*>(.*?)</h1>""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val titleTagRegex = Regex(
        pattern = """<title\b[^>]*>(.*?)</title>""",
        options = setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)
    )

    private val ogImageRegex = Regex(
        pattern = """<meta\b[^>]*property\s*=\s*["']og:image["'][^>]*content\s*=\s*["']([^"']+)["'][^>]*>""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val jsonImageUrlRegex = Regex(
        pattern = """["'](https?://[^"'\s<>]+\.(?:jpg|jpeg|png|webp)(?:\?[^"'\s<>]*)?)["']""",
        options = setOf(RegexOption.IGNORE_CASE)
    )

    private val attrPatterns = mapOf(
        "data-full" to Regex("""\bdata-full\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        "data-large-file" to Regex("""\bdata-large-file\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        "data-orig-file" to Regex("""\bdata-orig-file\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        "data-original" to Regex("""\bdata-original\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        "data-lazy-src" to Regex("""\bdata-lazy-src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        "data-src" to Regex("""\bdata-src\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        "src" to Regex("""\bsrc\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        "srcset" to Regex("""\bsrcset\s*=\s*["']([^"']+)["']""", RegexOption.IGNORE_CASE),
        "alt" to Regex("""\balt\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "title" to Regex("""\btitle\s*=\s*["']([^"']*)["']""", RegexOption.IGNORE_CASE),
        "width" to Regex("""\bwidth\s*=\s*["'](\d+)["']""", RegexOption.IGNORE_CASE),
        "height" to Regex("""\bheight\s*=\s*["'](\d+)["']""", RegexOption.IGNORE_CASE)
    )

    private val ignoredKeywords = listOf(
        "favicon", "logo", "sprite", "emoji", "gravatar", "avatar",
        "pixel.gif", "blank.gif", "spacer", "icon-16", "icon-32", "badge",
        "analytics", "doubleclick", "ads.", "banner-ad"
    )

    private val ignoredPostPathSegments = listOf(
        "/wp-admin", "/wp-login", "/wp-json", "/wp-content", "/wp-includes",
        "/category/", "/tag/", "/author/", "/page/", "/feed", "/comments",
        "/search", "/about", "/contact", "/privacy", "/terms", "/dmca", "/sitemap"
    )

    /**
     * Parses all candidate wallpaper images inside an HTML document or post content fragment.
     * When [postTitle] or [postCategory] is provided (e.g., from a blog post), every extracted
     * image inherits clean post metadata.
     */
    fun parseHtml(
        html: String,
        pageUrl: String = BASE_URL,
        postTitle: String? = null,
        postCategory: String? = null
    ): List<WallpaperItem> {
        val seenUrls = LinkedHashSet<String>()
        val results = mutableListOf<WallpaperItem>()
        val cleanPostTitle = postTitle?.let { decodeHtmlEntities(it) }?.takeIf { it.length >= 2 }
        val cleanPostCategory = postCategory?.let { decodeHtmlEntities(it) }?.takeIf { it.isNotBlank() }

        fun nextTitle(fallback: String): String {
            if (cleanPostTitle == null) return fallback
            return if (results.isEmpty()) cleanPostTitle else "$cleanPostTitle #${results.size + 1}"
        }

        // 1. Direct linked full-resolution images in <a href="...jpg/png/webp">
        anchorImageRegex.findAll(html).forEach { match ->
            val resolved = resolveHttpsUrl(match.groupValues[1], pageUrl)
            if (resolved != null && isCandidateWallpaperUrl(resolved) && seenUrls.add(resolved)) {
                val inferredTitle = inferTitleFromUrl(resolved)
                results.add(
                    WallpaperItem(
                        id = stableId(resolved),
                        title = nextTitle(inferredTitle),
                        category = cleanPostCategory ?: inferCategoryFromUrl(resolved, cleanPostTitle ?: inferredTitle),
                        imageUrl = resolved,
                        thumbnailUrl = resolved,
                        sourcePageUrl = pageUrl
                    )
                )
            }
        }

        // 2. <img> tags with lazy-load / srcset / high-res attributes
        imgTagRegex.findAll(html).forEach { match ->
            val tag = match.value
            val width = attrPatterns["width"]?.find(tag)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0
            val height = attrPatterns["height"]?.find(tag)?.groupValues?.getOrNull(1)?.toIntOrNull() ?: 0

            // Skip obvious tiny UI icons
            if ((width in 1..95) || (height in 1..95)) return@forEach

            val rawFull = attrPatterns["data-orig-file"]?.find(tag)?.groupValues?.getOrNull(1)
                ?: attrPatterns["data-full"]?.find(tag)?.groupValues?.getOrNull(1)
                ?: attrPatterns["data-large-file"]?.find(tag)?.groupValues?.getOrNull(1)
                ?: attrPatterns["data-original"]?.find(tag)?.groupValues?.getOrNull(1)
                ?: parseLargestFromSrcset(attrPatterns["srcset"]?.find(tag)?.groupValues?.getOrNull(1))
                ?: attrPatterns["data-lazy-src"]?.find(tag)?.groupValues?.getOrNull(1)
                ?: attrPatterns["data-src"]?.find(tag)?.groupValues?.getOrNull(1)
                ?: attrPatterns["src"]?.find(tag)?.groupValues?.getOrNull(1)

            val rawThumb = attrPatterns["data-lazy-src"]?.find(tag)?.groupValues?.getOrNull(1)
                ?: attrPatterns["data-src"]?.find(tag)?.groupValues?.getOrNull(1)
                ?: attrPatterns["src"]?.find(tag)?.groupValues?.getOrNull(1)
                ?: rawFull

            val fullUrl = rawFull?.let { resolveHttpsUrl(it, pageUrl) } ?: return@forEach
            val thumbUrl = rawThumb?.let { resolveHttpsUrl(it, pageUrl) } ?: fullUrl

            if (!isCandidateWallpaperUrl(fullUrl) || !seenUrls.add(fullUrl)) return@forEach

            val alt = attrPatterns["alt"]?.find(tag)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val titleAttr = attrPatterns["title"]?.find(tag)?.groupValues?.getOrNull(1)?.trim().orEmpty()
            val rawLabel = decodeHtmlEntities(
                when {
                    alt.length >= 3 -> alt
                    titleAttr.length >= 3 -> titleAttr
                    cleanPostTitle != null -> nextTitle(cleanPostTitle)
                    else -> inferTitleFromUrl(fullUrl)
                }
            )

            results.add(
                WallpaperItem(
                    id = stableId(fullUrl),
                    title = rawLabel,
                    category = cleanPostCategory ?: inferCategoryFromUrl(fullUrl, "$cleanPostTitle $rawLabel"),
                    imageUrl = fullUrl,
                    thumbnailUrl = thumbUrl,
                    width = width,
                    height = height,
                    sourcePageUrl = pageUrl
                )
            )
        }

        // 3. Inline JSON / script embedded image URLs if gallery renders client-side
        jsonImageUrlRegex.findAll(html).forEach { match ->
            val raw = match.groupValues[1].replace("\\/", "/")
            val resolved = resolveHttpsUrl(raw, pageUrl)
            if (resolved != null && isCandidateWallpaperUrl(resolved) && seenUrls.add(resolved)) {
                val inferred = inferTitleFromUrl(resolved)
                results.add(
                    WallpaperItem(
                        id = stableId(resolved),
                        title = nextTitle(inferred),
                        category = cleanPostCategory ?: inferCategoryFromUrl(resolved, cleanPostTitle ?: inferred),
                        imageUrl = resolved,
                        thumbnailUrl = resolved,
                        sourcePageUrl = pageUrl
                    )
                )
            }
        }

        // 4. OpenGraph fallback image
        ogImageRegex.findAll(html).forEach { match ->
            val resolved = resolveHttpsUrl(match.groupValues[1], pageUrl)
            if (resolved != null && isCandidateWallpaperUrl(resolved) && seenUrls.add(resolved)) {
                val inferred = inferTitleFromUrl(resolved)
                results.add(
                    WallpaperItem(
                        id = stableId(resolved),
                        title = nextTitle(inferred),
                        category = cleanPostCategory ?: inferCategoryFromUrl(resolved, cleanPostTitle ?: inferred),
                        imageUrl = resolved,
                        thumbnailUrl = resolved,
                        sourcePageUrl = pageUrl
                    )
                )
            }
        }

        return results
    }

    /**
     * Discovers same-host individual post URLs linked from an index or archive HTML page
     * so we can crawl each post and collect all images inside it.
     */
    fun extractPostLinks(html: String, baseUrl: String = BASE_URL, maxLinks: Int = 15): List<String> {
        val baseHost = runCatching { URI(baseUrl).host?.lowercase(Locale.US) }.getOrNull() ?: return emptyList()
        val normalizedBase = baseUrl.trimEnd('/')
        val links = LinkedHashSet<String>()

        anchorHrefRegex.findAll(html).forEach { match ->
            if (links.size >= maxLinks) return@forEach
            val resolved = resolveHttpsUrl(match.groupValues[1], baseUrl) ?: return@forEach
            val cleaned = resolved.substringBefore("#").trimEnd('/')
            if (cleaned.equals(normalizedBase, ignoreCase = true)) return@forEach

            val uri = runCatching { URI(cleaned) }.getOrNull() ?: return@forEach
            val host = uri.host?.lowercase(Locale.US) ?: return@forEach
            if (host != baseHost) return@forEach

            val path = (uri.path ?: "").lowercase(Locale.US)
            if (path.isBlank() || path == "/") return@forEach
            if (ignoredPostPathSegments.any { path.contains(it) }) return@forEach
            if (path.endsWith(".jpg") || path.endsWith(".jpeg") || path.endsWith(".png") ||
                path.endsWith(".webp") || path.endsWith(".gif") || path.endsWith(".pdf") ||
                path.endsWith(".css") || path.endsWith(".js") || path.endsWith(".xml")
            ) {
                return@forEach
            }
            if (!uri.query.isNullOrBlank() && !uri.query.contains("p=")) return@forEach

            links.add(cleaned)
        }

        return links.toList()
    }

    /**
     * Extracts the human-readable heading or document title from a post HTML page.
     */
    fun extractDocumentTitle(html: String): String? {
        val h1 = h1Regex.find(html)?.groupValues?.getOrNull(1)
            ?.let { decodeHtmlEntities(it) }
            ?.takeIf { it.length >= 3 }
        if (h1 != null) return h1.take(64)

        val title = titleTagRegex.find(html)?.groupValues?.getOrNull(1)
            ?.let { decodeHtmlEntities(it) }
            ?.substringBefore(" – ")
            ?.substringBefore(" - ")
            ?.substringBefore(" | ")
            ?.trim()
            ?.takeIf { it.length >= 3 }
        return title?.take(64)
    }

    private fun parseLargestFromSrcset(srcset: String?): String? {
        if (srcset.isNullOrBlank()) return null
        return srcset.split(",")
            .mapNotNull { entry ->
                val parts = entry.trim().split(Regex("\\s+"))
                val url = parts.firstOrNull()?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
                val descriptor = parts.getOrNull(1)?.removeSuffix("w")?.removeSuffix("x")?.toFloatOrNull() ?: 0f
                url to descriptor
            }
            .maxByOrNull { it.second }
            ?.first
    }

    fun resolveHttpsUrl(rawUrl: String, baseUrl: String = BASE_URL): String? {
        val cleaned = rawUrl.trim().replace("&amp;", "&")
        if (cleaned.isBlank() || cleaned.startsWith("data:") || cleaned.startsWith("javascript:")) {
            return null
        }
        return try {
            val resolved = when {
                cleaned.startsWith("//") -> "https:$cleaned"
                cleaned.startsWith("http://", ignoreCase = true) ->
                    "https://" + cleaned.substringAfter("://")
                cleaned.startsWith("https://", ignoreCase = true) -> cleaned
                else -> URI(baseUrl).resolve(cleaned).toString().let {
                    if (it.startsWith("http://", ignoreCase = true)) {
                        "https://" + it.substringAfter("://")
                    } else {
                        it
                    }
                }
            }
            if (resolved.startsWith("https://", ignoreCase = true)) resolved else null
        } catch (_: Exception) {
            null
        }
    }

    private fun isCandidateWallpaperUrl(url: String): Boolean {
        val lower = url.lowercase(Locale.US)
        if (ignoredKeywords.any { lower.contains(it) }) return false
        if (lower.endsWith(".svg") || lower.contains(".svg?") || lower.endsWith(".ico")) return false
        val path = lower.substringBefore("?")
        return path.endsWith(".jpg") ||
            path.endsWith(".jpeg") ||
            path.endsWith(".png") ||
            path.endsWith(".webp") ||
            lower.contains("/wp-content/uploads/") ||
            lower.contains("/images/") ||
            lower.contains("/wallpapers/") ||
            lower.contains("blogger.googleusercontent.com")
    }

    fun inferTitleFromUrl(url: String): String {
        val path = url.substringBefore("?").substringAfterLast("/")
        val withoutExt = path.substringBeforeLast(".")
            .replace(Regex("[-_]+"), " ")
            .replace(Regex("\\b\\d{3,4}x\\d{3,4}\\b"), "")
            .trim()
        if (withoutExt.isBlank() || withoutExt.length < 2) return "CutePics Wallpaper"
        return withoutExt.split(" ")
            .filter { it.isNotBlank() }
            .joinToString(" ") { word ->
                word.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
            .take(48)
    }

    fun inferCategoryFromUrl(url: String, title: String = ""): String {
        val lower = "$url $title".lowercase(Locale.US)
        return when {
            lower.contains("cat") || lower.contains("kitten") || lower.contains("puppy") || lower.contains("dog") || lower.contains("pet") || lower.contains("animal") -> "Cute Pets"
            lower.contains("nature") || lower.contains("flower") || lower.contains("sky") || lower.contains("sunset") || lower.contains("mountain") || lower.contains("ocean") -> "Nature"
            lower.contains("anime") || lower.contains("kawaii") || lower.contains("pastel") || lower.contains("art") -> "Aesthetic"
            lower.contains("space") || lower.contains("moon") || lower.contains("star") || lower.contains("night") || lower.contains("dark") -> "Night Sky"
            lower.contains("minimal") || lower.contains("abstract") || lower.contains("gradient") -> "Minimal"
            else -> "Featured"
        }
    }

    fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#039;", "'")
            .replace("&#8217;", "’")
            .replace("&#8211;", "–")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("<[^>]+>"), "")
            .trim()
    }

    fun stableId(seed: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(seed.toByteArray())
        return digest.take(12).joinToString("") { "%02x".format(it) }
    }
}
