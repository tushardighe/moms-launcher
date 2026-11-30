package app.momslauncher.domain

import app.momslauncher.data.YouTubeType
import app.momslauncher.data.YouTubeType.Channel
import app.momslauncher.data.YouTubeType.Playlist
import org.junit.Assert.assertEquals
import org.junit.Test

class YouTubeLinksTest {

    private val channelId = "UCabcdefghijklmnopqrstuv" // UC + 22
    private val videoId = "dQw4w9WgXcQ"
    private val listId = "PLx0sYbCqOb8TBPRdmBHs5Iftvv9TPboYG"

    private fun valid(url: String, autoplays: Boolean = false) = LinkResult.Valid(url, autoplays)
    private fun invalid(reason: InvalidReason) = LinkResult.Invalid(reason)
    private fun parse(type: YouTubeType, raw: String) = YouTubeLinks.parse(type, raw)

    // ---- Empty

    @Test fun blankIsEmpty() {
        assertEquals(LinkResult.Empty, parse(Channel, ""))
        assertEquals(LinkResult.Empty, parse(Playlist, "   \n\t "))
    }

    // ---- Channel forms with every prefix

    @Test fun handleAcceptedWithAnyPrefix() {
        val expected = valid("https://www.youtube.com/@bhajans")
        for (prefix in prefixes) {
            assertEquals(prefix, expected, parse(Channel, "${prefix}youtube.com/@bhajans"))
        }
    }

    @Test fun channelIdAcceptedWithAnyPrefix() {
        val expected = valid("https://www.youtube.com/channel/$channelId")
        for (prefix in prefixes) {
            assertEquals(prefix, expected, parse(Channel, "${prefix}youtube.com/channel/$channelId"))
        }
    }

    @Test fun customNameAcceptedWithAnyPrefix() {
        val expected = valid("https://www.youtube.com/c/OldFilmSongs")
        for (prefix in prefixes) {
            assertEquals(prefix, expected, parse(Channel, "${prefix}youtube.com/c/OldFilmSongs"))
        }
    }

    @Test fun channelDropsTrackingAndTabsAndFragment() {
        assertEquals(valid("https://www.youtube.com/@news"), parse(Channel, "https://youtube.com/@news?si=AbC123"))
        assertEquals(valid("https://www.youtube.com/@news"), parse(Channel, "https://www.youtube.com/@news/videos"))
        assertEquals(valid("https://www.youtube.com/@news"), parse(Channel, "youtube.com/@news/#top"))
        assertEquals(
            valid("https://www.youtube.com/channel/$channelId"),
            parse(Channel, "m.youtube.com/channel/$channelId/featured?si=x&feature=share"),
        )
    }

    @Test fun channelToleratesCaseWhitespaceTrailingDotAndDefaultPort() {
        assertEquals(valid("https://www.youtube.com/@Yoga"), parse(Channel, "  HTTPS://WWW.YOUTUBE.COM/@Yoga \n"))
        assertEquals(valid("https://www.youtube.com/@Yoga"), parse(Channel, "https://youtube.com./@Yoga"))
        assertEquals(valid("https://www.youtube.com/@Yoga"), parse(Channel, "https://youtube.com:443/@Yoga"))
        assertEquals(valid("https://www.youtube.com/@Yoga"), parse(Channel, "//youtube.com/@Yoga"))
    }

    @Test fun nonLatinHandleKept() {
        assertEquals(valid("https://www.youtube.com/@भजन"), parse(Channel, "youtube.com/@भजन"))
    }

    @Test fun malformedChannelPathsUnsupported() {
        val unsupported = invalid(InvalidReason.Unsupported)
        assertEquals(unsupported, parse(Channel, "youtube.com"))
        assertEquals(unsupported, parse(Channel, "https://www.youtube.com/"))
        assertEquals(unsupported, parse(Channel, "youtube.com/@"))
        assertEquals(unsupported, parse(Channel, "youtube.com/channel/"))
        assertEquals(unsupported, parse(Channel, "youtube.com/channel/UCtooShort"))
        assertEquals(unsupported, parse(Channel, "youtube.com/channel/XX${channelId.drop(2)}"))
        assertEquals(unsupported, parse(Channel, "youtube.com/c/"))
        assertEquals(unsupported, parse(Channel, "youtube.com/user/someone"))
    }

    // ---- Playlist forms

    @Test fun barePlaylistAcceptedWithAnyPrefixAndDoesNotAutoplay() {
        val expected = valid("https://www.youtube.com/playlist?list=$listId", autoplays = false)
        for (prefix in prefixes) {
            assertEquals(prefix, expected, parse(Playlist, "${prefix}youtube.com/playlist?list=$listId"))
        }
    }

    @Test fun watchLinkWithListAutoplays() {
        val expected = valid("https://www.youtube.com/watch?v=$videoId&list=$listId", autoplays = true)
        for (prefix in prefixes) {
            assertEquals(prefix, expected, parse(Playlist, "${prefix}youtube.com/watch?v=$videoId&list=$listId"))
        }
        // Parameter order, tracking and extra parameters do not matter.
        assertEquals(expected, parse(Playlist, "https://www.youtube.com/watch?list=$listId&v=$videoId"))
        assertEquals(
            expected,
            parse(Playlist, "https://m.youtube.com/watch?v=$videoId&list=$listId&index=3&si=tRaCk&pp=abc"),
        )
    }

    @Test fun playlistStripsSi() {
        assertEquals(
            valid("https://www.youtube.com/playlist?list=$listId"),
            parse(Playlist, "https://youtube.com/playlist?si=abcdef&list=$listId"),
        )
    }

    @Test fun shortLinkWithListIsAWatchLink() {
        val expected = valid("https://www.youtube.com/watch?v=$videoId&list=$listId", autoplays = true)
        assertEquals(expected, parse(Playlist, "https://youtu.be/$videoId?list=$listId&si=xyz"))
        assertEquals(expected, parse(Playlist, "youtu.be/$videoId?list=$listId"))
    }

    @Test fun singleVideoLinkIsTheWrongTypeForPlaylistAndChannel() {
        assertEquals(invalid(InvalidReason.WrongType), parse(Playlist, "https://youtu.be/$videoId"))
        assertEquals(invalid(InvalidReason.WrongType), parse(Channel, "https://youtu.be/$videoId"))
        assertEquals(invalid(InvalidReason.WrongType), parse(Channel, "https://youtu.be/$videoId?list=$listId"))
        assertEquals(invalid(InvalidReason.WrongType), parse(Channel, "youtube.com/watch?v=$videoId"))
        assertEquals(invalid(InvalidReason.WrongType), parse(Playlist, "youtube.com/watch?v=$videoId"))
    }

    // ---- Video forms

    @Test fun videoLinksNormalizeToAWatchLinkThatAutoplays() {
        val expected = valid("https://www.youtube.com/watch?v=$videoId", autoplays = true)
        val forms = listOf(
            "https://www.youtube.com/watch?v=$videoId",
            "m.youtube.com/watch?v=$videoId&t=42s&si=tRaCk",
            "https://youtu.be/$videoId?si=abc",
            "youtube.com/shorts/$videoId",
            "https://www.youtube.com/live/$videoId?feature=share",
            "youtube.com/embed/$videoId",
            // A row marked Video plays just the video, even from a playlist's watch link.
            "https://www.youtube.com/watch?v=$videoId&list=$listId",
        )
        for (raw in forms) assertEquals(raw, expected, parse(YouTubeType.Video, raw))
    }

    @Test fun videoRejectsOtherKindsAndBadIds() {
        assertEquals(invalid(InvalidReason.WrongType), parse(YouTubeType.Video, "youtube.com/@bhajans"))
        assertEquals(invalid(InvalidReason.WrongType), parse(YouTubeType.Video, "youtube.com/playlist?list=$listId"))
        assertEquals(invalid(InvalidReason.Unsupported), parse(YouTubeType.Video, "youtube.com/watch?v=short"))
        assertEquals(invalid(InvalidReason.Unsupported), parse(YouTubeType.Video, "youtube.com/shorts/"))
        assertEquals(invalid(InvalidReason.NotYouTube), parse(YouTubeType.Video, "https://vimeo.com/123"))
    }

    @Test fun detectTypeFollowsTheLink() {
        assertEquals(Channel, YouTubeLinks.detectType("youtube.com/@bhajans"))
        assertEquals(Playlist, YouTubeLinks.detectType("youtube.com/watch?v=$videoId&list=$listId"))
        assertEquals(YouTubeType.Video, YouTubeLinks.detectType(" https://youtu.be/$videoId "))
        assertEquals(null, YouTubeLinks.detectType("youtube.com/user/someone"))
        assertEquals(null, YouTubeLinks.detectType("example.com"))
    }

    @Test fun incompletePlaylistLinksUnsupported() {
        val unsupported = invalid(InvalidReason.Unsupported)
        assertEquals(unsupported, parse(Playlist, "youtube.com/watch?list=$listId"))
        assertEquals(unsupported, parse(Playlist, "youtube.com/playlist"))
        assertEquals(unsupported, parse(Playlist, "youtube.com/playlist?list="))
        assertEquals(unsupported, parse(Playlist, "youtube.com/watch?v=short&list=$listId"))
        assertEquals(unsupported, parse(Playlist, "youtube.com/playlist?list=bad%20id"))
    }

    // ---- Wrong type

    @Test fun wrongTypeReported() {
        assertEquals(invalid(InvalidReason.WrongType), parse(Channel, "youtube.com/playlist?list=$listId"))
        assertEquals(invalid(InvalidReason.WrongType), parse(Channel, "youtube.com/watch?v=$videoId&list=$listId"))
        assertEquals(invalid(InvalidReason.WrongType), parse(Playlist, "youtube.com/@bhajans"))
    }

    // ---- Not YouTube

    @Test fun otherAndLookalikeHostsRejected() {
        val notYouTube = invalid(InvalidReason.NotYouTube)
        val hostile = listOf(
            "https://notyoutube.com/@bhajans",
            "https://youtube.com.evil.com/@bhajans",
            "https://www.youtube.com.evil.com/playlist?list=$listId",
            "https://evil.com/youtube.com/@bhajans",
            "https://youtube.com@evil.com/@bhajans",
            "https://www.youtube.co/@bhajans",
            "https://youtube.org/@bhajans",
            "https://music.youtube.com/playlist?list=$listId",
            "https://youtu.be.evil.com/$videoId?list=$listId",
            "https://youtube.com:8080/@bhajans",
            "ftp://youtube.com/@bhajans",
            "javascript:alert(1)",
            "mailto:someone@youtube.com",
            "file:///sdcard/youtube.com/@x",
            "not a link at all",
            "bhajans",
        )
        for (raw in hostile) {
            assertEquals(raw, notYouTube, parse(Channel, raw))
            assertEquals(raw, notYouTube, parse(Playlist, raw))
        }
    }

    private companion object {
        val prefixes = listOf(
            "", "www.", "m.",
            "https://", "https://www.", "https://m.",
            "http://", "http://www.", "http://m.",
        )
    }
}
