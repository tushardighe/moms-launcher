package app.momslauncher.domain

import app.momslauncher.data.AppEntry
import app.momslauncher.data.LauncherConfig
import app.momslauncher.data.YouTubeType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RemoteSheetTest {

    private val installed = mapOf(
        "whatsapp" to "com.whatsapp",
        "google photos" to "com.google.android.apps.photos",
        "youtube" to LauncherConfig.YOUTUBE_PACKAGE,
    )
    private val findApp: (String) -> String? = { installed[it.trim().lowercase()] }

    private fun parse(csv: String) = RemoteSheet.parse(csv, findApp)

    @Test fun readsAppsAndYouTubeRowsInOrder() {
        val sheet = parse(
            """
            Type,Label,Link or app
            App,,WhatsApp
            App,Photos,Google Photos
            Channel,Bhajans,https://m.youtube.com/@bhajans?si=abc
            Playlist,"Old songs, 1960s",https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123
            """.trimIndent(),
        )

        assertTrue(sheet.usable)
        assertEquals(emptyList<SheetProblem>(), sheet.problems)
        assertEquals(
            listOf(AppEntry("com.whatsapp"), AppEntry("com.google.android.apps.photos", "Photos")),
            sheet.apps,
        )
        assertEquals(listOf("Bhajans", "Old songs, 1960s"), sheet.youtube.map { it.label })
        assertEquals(listOf(YouTubeType.Channel, YouTubeType.Playlist), sheet.youtube.map { it.type })
        assertEquals("https://www.youtube.com/@bhajans", sheet.youtube[0].url)
        assertEquals("https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123", sheet.youtube[1].url)
        assertEquals(2, sheet.youtube.map { it.id }.toSet().size)
    }

    @Test fun appNamedInLabelColumnAndByPackage() {
        val sheet = parse("app,WhatsApp,\nAPP,,com.example.notinstalled\n")

        assertEquals(listOf(AppEntry("com.whatsapp"), AppEntry("com.example.notinstalled")), sheet.apps)
        assertTrue(sheet.usable)
    }

    @Test fun theLinkDecidesTheTypeWhenTheTypeColumnDisagrees() {
        val sheet = parse("Channel,Songs,youtube.com/playlist?list=PL123\nPlaylist,News,youtube.com/@news\n")

        assertEquals(listOf(YouTubeType.Playlist, YouTubeType.Channel), sheet.youtube.map { it.type })
        assertTrue(sheet.usable)
    }

    @Test fun singleVideoRows() {
        val sheet = parse(
            "Video,Aarti,https://youtu.be/dQw4w9WgXcQ?si=x\n" +
                "Video,One song,https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL123\n" +
                "Channel,Marked wrongly,youtube.com/shorts/dQw4w9WgXcQ\n",
        )

        assertTrue(sheet.usable)
        assertEquals(List(3) { YouTubeType.Video }, sheet.youtube.map { it.type })
        assertEquals(List(3) { "https://www.youtube.com/watch?v=dQw4w9WgXcQ" }, sheet.youtube.map { it.url })
    }

    @Test fun mistakesBlockTheWholeSheet() {
        val sheet = parse(
            "Channel,Bhajans,youtube.com/@bhajans\n" +
                "Channel,Broken,https://example.com/x\n" +
                "Movie,Thing,hello\n" +
                "Playlist,,youtube.com/playlist?list=PL123\n" +
                "App,,\n",
        )

        assertTrue(sheet.blocked)
        assertFalse(sheet.usable)
        assertEquals(
            listOf(
                SheetProblem(2, SheetProblemKind.BadLink),
                SheetProblem(3, SheetProblemKind.UnknownType),
                SheetProblem(5, SheetProblemKind.MissingApp),
            ),
            sheet.problems,
        )
    }

    @Test fun unknownAppsAndExtraRowsAreSkippedWithoutBlocking() {
        val apps = (1..6).joinToString("") { "App,,com.example.app$it\n" }
        val tiles = (1..LauncherConfig.MAX_YOUTUBE_TILES + 1).joinToString("") { "Channel,Tile $it,youtube.com/@name$it\n" }
        val sheet = parse("App,,Some Game\nApp,,YouTube\nApp,,WhatsApp\nApp,,whatsapp\n$apps$tiles")

        assertTrue(sheet.usable)
        assertEquals(LauncherConfig.MAX_APPS, sheet.apps.size)
        assertEquals(LauncherConfig.MAX_YOUTUBE_TILES, sheet.youtube.size)
        assertEquals(
            listOf(
                SheetProblemKind.AppNotFound,
                SheetProblemKind.TooManyApps,
                SheetProblemKind.TooManyApps,
                SheetProblemKind.TooManyYouTube,
            ),
            sheet.problems.map { it.kind },
        )
        assertEquals(1, sheet.problems.first().row)
    }

    @Test fun blankCommentAndHeaderRowsAreIgnoredAndAnEmptySheetIsNotUsable() {
        val sheet = parse("\uFEFFType,Label,Link or app\r\n,,\r\n# note,x,y\r\n")

        assertEquals(emptyList<SheetProblem>(), sheet.problems)
        assertTrue(sheet.empty)
        assertFalse(sheet.usable)
    }

    @Test fun csvQuoting() {
        assertEquals(
            listOf(listOf("a", "b,c", "say \"hi\""), listOf("line\nbreak", "", "z")),
            RemoteSheet.parseCsv("a,\"b,c\",\"say \"\"hi\"\"\"\r\n\"line\nbreak\",,z"),
        )
    }

    @Test fun googleLinksBecomeCsvLinks() {
        val published = "https://docs.google.com/spreadsheets/d/e/2PACX-1vAbC_d-9/pub?output=csv"
        assertEquals(published, RemoteSheet.fetchUrl(" $published "))
        assertEquals(published, RemoteSheet.fetchUrl("docs.google.com/spreadsheets/d/e/2PACX-1vAbC_d-9/pubhtml"))
        assertEquals(
            "https://docs.google.com/spreadsheets/d/e/2PACX-1vAbC_d-9/pub?gid=42&single=true&output=csv",
            RemoteSheet.fetchUrl("https://docs.google.com/spreadsheets/d/e/2PACX-1vAbC_d-9/pubhtml?gid=42&single=true"),
        )
        assertEquals(
            "https://docs.google.com/spreadsheets/d/1AbC_d-9/export?format=csv&gid=7",
            RemoteSheet.fetchUrl("https://docs.google.com/spreadsheets/d/1AbC_d-9/edit?usp=sharing#gid=7"),
        )
        assertEquals(
            "https://docs.google.com/spreadsheets/d/1AbC_d-9/export?format=csv",
            RemoteSheet.fetchUrl("https://docs.google.com/spreadsheets/d/1AbC_d-9/edit"),
        )
    }

    @Test fun otherLinksMustBeHttps() {
        assertEquals("https://example.com/tiles.csv", RemoteSheet.fetchUrl("example.com/tiles.csv"))
        assertNull(RemoteSheet.fetchUrl("http://example.com/tiles.csv"))
        assertNull(RemoteSheet.fetchUrl(""))
        assertNull(RemoteSheet.fetchUrl("not a link"))
        assertNull(RemoteSheet.fetchUrl("https://localhost/x"))
        assertNull(RemoteSheet.fetchUrl("https://user@example.com/x"))
    }
}
