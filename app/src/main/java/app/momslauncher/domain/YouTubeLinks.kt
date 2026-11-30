package app.momslauncher.domain

import app.momslauncher.data.YouTubeType
import java.net.URI
import java.net.URISyntaxException
import java.net.URLDecoder

sealed interface LinkResult {
    /** The field is blank. */
    data object Empty : LinkResult

    data class Invalid(val reason: InvalidReason) : LinkResult

    /**
     * [normalizedUrl] is always `https://www.youtube.com/...` with tracking parameters removed.
     * [autoplays] is true for a playlist saved from a watch link (`v=` plus `list=`).
     */
    data class Valid(val normalizedUrl: String, val autoplays: Boolean) : LinkResult
}

enum class InvalidReason {
    /** Not a link to youtube.com at all (other site, lookalike host, bad scheme, garbage). */
    NotYouTube,

    /** A YouTube link of the other type, e.g. a playlist link with Channel selected. */
    WrongType,

    /** A YouTube link, but not one of the accepted forms (a single video, the home page...). */
    Unsupported,
}

/**
 * Validation and normalization of the links typed in admin (PRD 7.4).
 *
 * Channel: `youtube.com/@handle`, `/channel/UC...`, `/c/name`; any trailing tab such as `/videos`
 * and every query parameter is dropped. Playlist: `/playlist?list=...` (opens the playlist page) or
 * a watch link with both `v=` and `list=` (starts playing); `youtu.be/VIDEO?list=...` is the short
 * form of such a watch link and is accepted the same way. Video: a watch link, `youtu.be/ID`, or a
 * `/shorts/`, `/live/` or `/embed/` link; it plays that one video, and any `list=` is dropped.
 * Scheme, `www.` and `m.` are optional.
 */
object YouTubeLinks {

    private val YOUTUBE_HOSTS = setOf("youtube.com", "www.youtube.com", "m.youtube.com")
    private val SHORT_HOSTS = setOf("youtu.be", "www.youtu.be")
    private const val BASE = "https://www.youtube.com"
    private val VIDEO_PATHS = setOf("shorts", "live", "embed", "v")

    private val CHANNEL_ID = Regex("UC[A-Za-z0-9_-]{22}")
    private val VIDEO_ID = Regex("[A-Za-z0-9_-]{11}")
    private val LIST_ID = Regex("[A-Za-z0-9_-]+")
    private val NAME = Regex("[^\\s/?#]+")
    private val HAS_SCHEME = Regex("^[A-Za-z][A-Za-z0-9+.-]*:")

    fun parse(type: YouTubeType, raw: String): LinkResult {
        val text = raw.trim()
        if (text.isEmpty()) return LinkResult.Empty
        val link = parseLink(text) ?: return LinkResult.Invalid(InvalidReason.NotYouTube)

        val own = when (type) {
            YouTubeType.Channel -> channelUrl(link)?.let { LinkResult.Valid(it, autoplays = false) }
            YouTubeType.Playlist -> playlist(link)
            YouTubeType.Video -> videoUrl(link)?.let { LinkResult.Valid(it, autoplays = true) }
        }
        return own ?: LinkResult.Invalid(
            if (naturalType(link) != null) InvalidReason.WrongType else InvalidReason.Unsupported,
        )
    }

    /**
     * What kind of YouTube link [raw] is, or null if it is none of the accepted forms. A watch link
     * with a `list=` counts as a playlist; without one, as a video.
     */
    fun detectType(raw: String): YouTubeType? = parseLink(raw.trim())?.let(::naturalType)

    private fun naturalType(link: Link): YouTubeType? = when {
        channelUrl(link) != null -> YouTubeType.Channel
        playlist(link) != null -> YouTubeType.Playlist
        videoUrl(link) != null -> YouTubeType.Video
        else -> null
    }

    /** One video: a watch link, `youtu.be/ID`, or a `/shorts/`, `/live/` or `/embed/` link. */
    private fun videoUrl(link: Link): String? {
        val s = link.segments
        val id = when {
            link.short && s.size == 1 -> s[0]
            !link.short && s == listOf("watch") -> link.query["v"]
            !link.short && s.size == 2 && s[0] in VIDEO_PATHS -> s[1]
            else -> null
        }
        return if (id != null && VIDEO_ID.matches(id)) "$BASE/watch?v=$id" else null
    }

    private class Link(val short: Boolean, val segments: List<String>, val query: Map<String, String>)

    private fun parseLink(text: String): Link? {
        // "mailto:x" or "javascript:..." have a scheme but no "//"; treat those as not YouTube.
        val withScheme = when {
            text.startsWith("//") -> "https:$text"
            HAS_SCHEME.containsMatchIn(text) && !text.substringBefore(':').contains('.') -> text
            else -> "https://$text"
        }
        val uri = try {
            URI(withScheme)
        } catch (_: URISyntaxException) {
            return null
        }
        val scheme = uri.scheme?.lowercase() ?: return null
        if (scheme != "https" && scheme != "http") return null
        if (uri.rawUserInfo != null) return null // youtube.com@evil.com
        if (uri.port != -1 && uri.port != 80 && uri.port != 443) return null
        val host = uri.host?.lowercase()?.removeSuffix(".") ?: return null
        val short = when (host) {
            in YOUTUBE_HOSTS -> false
            in SHORT_HOSTS -> true
            else -> return null
        }
        val segments = (uri.rawPath ?: "").split('/').filter { it.isNotEmpty() }
        return Link(short, segments, parseQuery(uri.rawQuery))
    }

    private fun parseQuery(rawQuery: String?): Map<String, String> {
        if (rawQuery.isNullOrEmpty()) return emptyMap()
        val result = LinkedHashMap<String, String>()
        for (part in rawQuery.split('&')) {
            if (part.isEmpty()) continue
            val key = decode(part.substringBefore('=')) ?: continue
            val value = decode(part.substringAfter('=', "")) ?: continue
            result.putIfAbsent(key, value)
        }
        return result
    }

    private fun decode(s: String): String? =
        try {
            URLDecoder.decode(s, "UTF-8")
        } catch (_: IllegalArgumentException) {
            null
        }

    private fun channelUrl(link: Link): String? {
        if (link.short) return null
        val s = link.segments
        val first = s.firstOrNull() ?: return null
        return when {
            first.startsWith("@") && first.length > 1 && NAME.matches(first) -> "$BASE/$first"
            first == "channel" && s.size >= 2 && CHANNEL_ID.matches(s[1]) -> "$BASE/channel/${s[1]}"
            first == "c" && s.size >= 2 && NAME.matches(s[1]) -> "$BASE/c/${s[1]}"
            else -> null
        }
    }

    private fun playlist(link: Link): LinkResult.Valid? {
        val list = link.query["list"]?.takeIf { LIST_ID.matches(it) } ?: return null
        val s = link.segments
        val video = when {
            link.short && s.size == 1 -> s[0]
            !link.short && s == listOf("watch") -> link.query["v"]
            !link.short && s == listOf("playlist") ->
                return LinkResult.Valid("$BASE/playlist?list=$list", autoplays = false)
            else -> null
        }
        if (video == null || !VIDEO_ID.matches(video)) return null
        return LinkResult.Valid("$BASE/watch?v=$video&list=$list", autoplays = true)
    }
}
