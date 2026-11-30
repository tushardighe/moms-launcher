package app.momslauncher.domain

import java.net.URI
import java.net.URISyntaxException

/**
 * Where the picture on a YouTube tile comes from, in order of preference:
 * the admin's own picture link, the thumbnail of the video in a watch link, or the preview picture
 * (`og:image`) of the channel or playlist page.
 */
object Thumbnails {

    private val VIDEO_PARAM = Regex("[?&]v=([A-Za-z0-9_-]{11})(?:&|$)")
    private val THUMBNAIL_VIDEO = Regex("/vi(?:_webp)?/([A-Za-z0-9_-]{11})/")
    private val META_TAG = Regex("<meta\\s[^>]*>", RegexOption.IGNORE_CASE)
    private val OG_IMAGE = Regex("property\\s*=\\s*[\"']og:image[\"']", RegexOption.IGNORE_CASE)
    private val OG_TITLE = Regex("property\\s*=\\s*[\"']og:title[\"']", RegexOption.IGNORE_CASE)
    private val CONTENT = Regex("content\\s*=\\s*(?:\"([^\"]*)\"|'([^']*)')", RegexOption.IGNORE_CASE)
    private val ENTITY = Regex("&(#[0-9]{1,7}|#[xX][0-9A-Fa-f]{1,6}|[A-Za-z]{2,8});")
    private val NAMED_ENTITIES = mapOf("amp" to "&", "quot" to "\"", "apos" to "'", "lt" to "<", "gt" to ">", "nbsp" to " ")
    private val WHITESPACE = Regex("\\s+")
    private val HAS_SCHEME = Regex("^[A-Za-z][A-Za-z0-9+.-]*://")
    private val DRIVE_FILE = Regex("^/file/d/([A-Za-z0-9_-]+)")
    private val DRIVE_ID_PARAM = Regex("(?:^|&)id=([A-Za-z0-9_-]+)")

    /** Identifies a tile's picture in the cache: it changes when the picture or the link changes. */
    fun key(picture: String, normalizedUrl: String): String = picture.trim().ifEmpty { normalizedUrl }

    /**
     * The address to download for a picture link the admin gave, or null if it cannot be used. Only
     * https is accepted. A Google Drive share link is turned into its direct download form.
     */
    fun pictureUrl(raw: String): String? {
        val text = raw.trim()
        if (text.isEmpty() || text.any { it.isWhitespace() }) return null
        val withScheme = if (HAS_SCHEME.containsMatchIn(text)) text else "https://$text"
        val uri = try {
            URI(withScheme)
        } catch (_: URISyntaxException) {
            return null
        }
        if (!uri.scheme.equals("https", ignoreCase = true)) return null
        if (uri.rawUserInfo != null) return null
        val host = uri.host?.lowercase() ?: return null
        if (!host.contains('.')) return null

        if (host == "drive.google.com") {
            val id = DRIVE_FILE.find(uri.rawPath ?: "")?.groupValues?.get(1)
                ?: DRIVE_ID_PARAM.find(uri.rawQuery ?: "")?.groupValues?.get(1)
            if (id != null) return "https://drive.google.com/uc?export=download&id=$id"
        }
        return uri.toString()
    }

    /** The video in a normalized watch link, or null for channel and playlist-page links. */
    fun videoId(normalizedUrl: String): String? = VIDEO_PARAM.find(normalizedUrl)?.groupValues?.get(1)

    /** A video's thumbnails, sharpest first. The larger ones do not exist for every video. */
    fun videoThumbnailUrls(videoId: String): List<String> = listOf(
        "https://i.ytimg.com/vi/$videoId/maxresdefault.jpg",
        "https://i.ytimg.com/vi/$videoId/hq720.jpg",
        "https://i.ytimg.com/vi/$videoId/mqdefault.jpg",
    )

    /** The preview picture a web page declares (`<meta property="og:image" content="...">`). */
    fun ogImage(html: String): String? =
        metaContents(html, OG_IMAGE).map { it.trim() }.firstOrNull { it.startsWith("https://") }

    /**
     * The title a web page declares (`og:title`): on YouTube, the channel's name or the playlist's
     * or video's title.
     */
    fun ogTitle(html: String): String? =
        metaContents(html, OG_TITLE)
            .map { it.replace(WHITESPACE, " ").trim() }
            .firstOrNull { it.isNotEmpty() }

    private fun metaContents(html: String, property: Regex): Sequence<String> =
        META_TAG.findAll(html)
            .filter { property.containsMatchIn(it.value) }
            .mapNotNull { tag ->
                val match = CONTENT.find(tag.value) ?: return@mapNotNull null
                decodeEntities(match.groupValues[1].ifEmpty { match.groupValues[2] })
            }

    private fun decodeEntities(text: String): String = ENTITY.replace(text) { match ->
        val name = match.groupValues[1]
        when {
            name.startsWith("#x") || name.startsWith("#X") -> name.drop(2).toIntOrNull(16)?.let(::codePoint)
            name.startsWith("#") -> name.drop(1).toIntOrNull()?.let(::codePoint)
            else -> NAMED_ENTITIES[name]
        } ?: match.value
    }

    private fun codePoint(code: Int): String? =
        if (Character.isValidCodePoint(code) && code != 0) String(Character.toChars(code)) else null

    /** The video a YouTube thumbnail address belongs to (a playlist's preview is its first video's). */
    fun videoIdFromThumbnail(url: String): String? = THUMBNAIL_VIDEO.find(url)?.groupValues?.get(1)
}
