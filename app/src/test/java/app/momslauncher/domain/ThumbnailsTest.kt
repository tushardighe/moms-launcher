package app.momslauncher.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ThumbnailsTest {

    @Test fun videoIdComesOnlyFromWatchLinks() {
        assertEquals("dQw4w9WgXcQ", Thumbnails.videoId("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123"))
        assertNull(Thumbnails.videoId("https://www.youtube.com/playlist?list=PL123"))
        assertNull(Thumbnails.videoId("https://www.youtube.com/@NASA"))
    }

    @Test fun previewPictureIsReadFromThePage() {
        val html = """<head><meta name="x" content="y"><meta property="og:title" content="NASA">
            <meta property="og:image" content="https://i.ytimg.com/vi/0VH1Lim8gL8/hqdefault.jpg?sqp=a&amp;rs=b"></head>"""
        val image = Thumbnails.ogImage(html)

        assertEquals("https://i.ytimg.com/vi/0VH1Lim8gL8/hqdefault.jpg?sqp=a&rs=b", image)
        assertEquals("0VH1Lim8gL8", Thumbnails.videoIdFromThumbnail(image!!))
        assertEquals(
            "https://yt3.googleusercontent.com/abc=s900",
            Thumbnails.ogImage("<meta content='https://yt3.googleusercontent.com/abc=s900' property='og:image'>"),
        )
        assertNull(Thumbnails.videoIdFromThumbnail("https://yt3.googleusercontent.com/abc=s900"))
        assertNull(Thumbnails.ogImage("<html><body>Before you continue</body></html>"))
        assertNull(Thumbnails.ogImage("<meta property=\"og:image\" content=\"http://insecure.example/x.jpg\">"))
    }

    @Test fun titleIsReadFromThePageAndDecoded() {
        val html = """<meta property="og:image" content="https://x.example/a.jpg">
            <meta property="og:title" content="Swami&#39;s talk &amp; Q&amp;A  &quot;live&quot; &#x2014; It's on">"""

        assertEquals("Swami's talk & Q&A \"live\" — It's on", Thumbnails.ogTitle(html))
        assertNull(Thumbnails.ogTitle("<meta property=\"og:title\" content=\"\">"))
        assertNull(Thumbnails.ogTitle("<title>Only a title tag</title>"))
    }

    @Test fun sheetRowWithoutALabelIsAccepted() {
        val sheet = RemoteSheet.parse("Channel,,youtube.com/@news\nVideo,,youtu.be/dQw4w9WgXcQ\n") { null }

        assertEquals(true, sheet.usable)
        assertEquals(emptyList<SheetProblem>(), sheet.problems)
        assertEquals(listOf("", ""), sheet.youtube.map { it.label })
    }

    @Test fun ownPictureMustBeHttpsAndDriveLinksBecomeDownloads() {
        assertEquals("https://example.com/a.jpg", Thumbnails.pictureUrl(" example.com/a.jpg "))
        assertNull(Thumbnails.pictureUrl("http://example.com/a.jpg"))
        assertNull(Thumbnails.pictureUrl("my photo"))
        assertNull(Thumbnails.pictureUrl(""))
        assertEquals(
            "https://drive.google.com/uc?export=download&id=1AbC_d-9",
            Thumbnails.pictureUrl("https://drive.google.com/file/d/1AbC_d-9/view?usp=sharing"),
        )
        assertEquals(
            "https://drive.google.com/uc?export=download&id=1AbC_d-9",
            Thumbnails.pictureUrl("https://drive.google.com/open?id=1AbC_d-9"),
        )
    }

    @Test fun keyChangesWithThePictureOrTheLink() {
        assertEquals("https://www.youtube.com/@NASA", Thumbnails.key("  ", "https://www.youtube.com/@NASA"))
        assertEquals("https://example.com/a.jpg", Thumbnails.key("https://example.com/a.jpg", "https://www.youtube.com/@NASA"))
    }

    @Test fun sheetPictureColumn() {
        val sheet = RemoteSheet.parse(
            "Channel,News,youtube.com/@news,https://example.com/a.jpg\n" +
                "Channel,Songs,youtube.com/@songs,my photo\n" +
                "Channel,Talks,youtube.com/@talks\n",
        ) { null }

        assertEquals(listOf("https://example.com/a.jpg", "", ""), sheet.youtube.map { it.picture })
        assertEquals(listOf(SheetProblem(2, SheetProblemKind.BadPicture)), sheet.problems)
        assertEquals(true, sheet.usable)
    }
}
