package app.momslauncher

import androidx.compose.ui.graphics.ImageBitmap
import app.momslauncher.data.AppEntry
import app.momslauncher.data.LauncherConfig
import app.momslauncher.data.YouTubeEntry
import app.momslauncher.data.YouTubeType
import app.momslauncher.platform.AppInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.lang.reflect.Proxy

class BuildStateTest {

    // ImageBitmap needs an Android Bitmap; tests only need an opaque, comparable stand-in.
    private fun fakeIcon(): ImageBitmap = Proxy.newProxyInstance(
        ImageBitmap::class.java.classLoader,
        arrayOf(ImageBitmap::class.java),
    ) { proxy, method, args ->
        when (method.name) {
            "equals" -> proxy === args?.get(0)
            "hashCode" -> System.identityHashCode(proxy)
            "toString" -> "FakeIcon"
            else -> throw UnsupportedOperationException(method.name)
        }
    } as ImageBitmap

    private val youtube = AppInfo(LauncherConfig.YOUTUBE_PACKAGE, "YouTube", fakeIcon())
    private val solitaire = AppInfo("com.example.solitaire", "Solitaire", fakeIcon())
    private val sudoku = AppInfo("com.example.sudoku", "Sudoku", fakeIcon())

    private val channel = YouTubeEntry("a", "Bhajans", YouTubeType.Channel, "https://www.youtube.com/@bhajans")
    private val playlist = YouTubeEntry(
        "b",
        "Old film songs",
        YouTubeType.Playlist,
        "https://www.youtube.com/playlist?list=PLx0sYbCqOb8TBPRdmBHs5Iftvv9TPboYG",
    )
    private val emptyRow = YouTubeEntry("c", "Nothing yet", YouTubeType.Channel, "")
    private val invalidRow = YouTubeEntry("d", "Broken", YouTubeType.Channel, "not a link")

    private fun state(
        config: LauncherConfig,
        apps: List<AppInfo> = listOf(youtube, solitaire, sudoku),
        screen: Screen = Screen.Home,
        loaded: Boolean = true,
    ) = buildState(config, apps, loaded, screen, filesAvailable = false)

    @Test fun uninstalledAppIsHiddenOnHerScreenButFlaggedInAdmin() {
        val config = LauncherConfig(apps = listOf(AppEntry(solitaire.packageName), AppEntry("com.example.gone")))
        val s = state(config)

        assertEquals(
            listOf(LauncherConfig.YOUTUBE_PACKAGE, solitaire.packageName),
            s.homeTiles.map { it.key },
        )
        val gone = s.adminApps.single { it.packageName == "com.example.gone" }
        assertFalse(gone.installed)
        assertNull(gone.icon)
        assertEquals("com.example.gone", gone.label)
        assertTrue(s.adminApps.single { it.packageName == solitaire.packageName }.installed)
    }

    @Test fun homeTilesKeepAdminOrderAfterYouTube() {
        val config = LauncherConfig(apps = listOf(AppEntry(sudoku.packageName), AppEntry(solitaire.packageName)))
        assertEquals(
            listOf(LauncherConfig.YOUTUBE_PACKAGE, sudoku.packageName, solitaire.packageName),
            state(config).homeTiles.map { it.key },
        )
    }

    @Test fun renamedLabelOverridesAppNameAndNullFallsBack() {
        val config = LauncherConfig(
            apps = listOf(AppEntry(solitaire.packageName, label = "Cards"), AppEntry(sudoku.packageName, label = null)),
        )
        val s = state(config)
        val labels = s.homeTiles.filterIsInstance<HomeTile.App>().associate { it.packageName to it.label }
        assertEquals("Cards", labels[solitaire.packageName])
        assertEquals("Sudoku", labels[sudoku.packageName])
        assertEquals("Cards", s.adminApps.first().label)
        assertEquals("Cards", s.adminApps.first().customLabel)
        assertNull(s.adminApps.last().customLabel)
    }

    @Test fun youTubeTileUsesFallbackWhenYouTubeIsNotInstalled() {
        val tile = state(LauncherConfig(), apps = listOf(solitaire)).homeTiles.first() as HomeTile.YouTube
        assertNull(tile.icon)
        assertEquals(HomeTile.YouTube.DEFAULT_LABEL, tile.label)
    }

    @Test fun onlyValidYouTubeRowsBecomeHerTiles() {
        val config = LauncherConfig(youtube = listOf(channel, emptyRow, playlist, invalidRow))
        val s = state(config)
        assertEquals(listOf("a", "b"), s.youtubeTiles.map { it.id })
        assertEquals(4, s.youtubeRows.size)
    }

    @Test fun youTubeScreenFallsBackToHomeWithFewerThanTwoTiles() {
        val one = LauncherConfig(youtube = listOf(channel, invalidRow))
        assertEquals(Screen.Home, state(one, screen = Screen.YouTube).screen)

        val two = LauncherConfig(youtube = listOf(channel, playlist))
        assertEquals(Screen.YouTube, state(two, screen = Screen.YouTube).screen)
        assertEquals(Screen.Admin, state(one, screen = Screen.Admin).screen)
    }

    @Test fun pickableAppsExcludeYouTube() {
        val s = state(LauncherConfig())
        assertEquals(listOf(solitaire.packageName, sudoku.packageName), s.pickableApps.map { it.packageName })
    }

    @Test fun loadedFlagIsPassedThrough() {
        assertFalse(state(LauncherConfig(), loaded = false).loaded)
        assertTrue(state(LauncherConfig()).loaded)
    }

    @Test fun youTubeHomeTapByTileCount() {
        assertEquals(YouTubeHomeTap.OpenApp, youTubeHomeTap(emptyList()))
        val first = YouTubeTile("a", "Bhajans", "https://www.youtube.com/@bhajans")
        assertEquals(YouTubeHomeTap.Play(first.url), youTubeHomeTap(listOf(first)))
        assertEquals(
            YouTubeHomeTap.ShowScreen,
            youTubeHomeTap(listOf(first, YouTubeTile("b", "", "https://www.youtube.com/@b"))),
        )
    }
}
