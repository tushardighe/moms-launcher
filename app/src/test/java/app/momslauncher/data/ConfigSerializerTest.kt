package app.momslauncher.data

import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class ConfigSerializerTest {

    private val full = LauncherConfig(
        apps = listOf(
            AppEntry("com.example.solitaire", null),
            AppEntry("com.example.ludo", "Ludo for Maa"),
        ),
        youtube = listOf(
            YouTubeEntry("a1", "Bhajans", YouTubeType.Playlist, "https://www.youtube.com/watch?v=dQw4w9WgXcQ&list=PL1"),
            YouTubeEntry("a2", "समाचार", YouTubeType.Channel, "https://www.youtube.com/@news"),
        ),
        appearance = Appearance(AccentColour.Lavender, TextSize.ExtraLarge, flowers = false, greetingName = "Maa"),
    )

    private suspend fun roundTrip(config: LauncherConfig): LauncherConfig {
        val out = ByteArrayOutputStream()
        ConfigSerializer.writeTo(config, out)
        return ConfigSerializer.readFrom(ByteArrayInputStream(out.toByteArray()))
    }

    private suspend fun read(text: String): LauncherConfig =
        ConfigSerializer.readFrom(ByteArrayInputStream(text.encodeToByteArray()))

    @Test fun roundTripKeepsEverything() = runTest {
        assertEquals(full, roundTrip(full))
        assertEquals(LauncherConfig(), roundTrip(LauncherConfig()))
    }

    @Test fun defaultsAreYouTubeOnlyRoseLargeFlowersNoName() {
        val d = ConfigSerializer.defaultValue
        assertTrue(d.apps.isEmpty())
        assertTrue(d.youtube.isEmpty())
        assertEquals(Appearance(AccentColour.Rose, TextSize.Large, flowers = true, greetingName = ""), d.appearance)
    }

    @Test fun readsPrdExampleDocument() = runTest {
        val json = """
            {
              "version": 1,
              "apps": [ { "package": "com.example.solitaire", "label": null } ],
              "youtube": [
                { "id": "a1", "label": "Bhajans", "type": "playlist", "url": "https://www.youtube.com/watch?v=x&list=y" },
                { "id": "a2", "label": "News", "type": "channel", "url": "https://www.youtube.com/@news" }
              ],
              "appearance": { "colour": "rose", "textSize": "large", "flowers": true, "greetingName": "" }
            }
        """.trimIndent()
        val config = read(json)
        assertEquals(listOf(AppEntry("com.example.solitaire", null)), config.apps)
        assertEquals(YouTubeType.Playlist, config.youtube[0].type)
        assertEquals(YouTubeType.Channel, config.youtube[1].type)
        assertEquals(Appearance(), config.appearance)
    }

    @Test fun writesPrdFieldNames() {
        val json = ConfigSerializer.encode(full)
        for (fragment in listOf(
            "\"version\":1", "\"package\":\"com.example.solitaire\"", "\"label\":null",
            "\"type\":\"playlist\"", "\"type\":\"channel\"", "\"colour\":\"lavender\"",
            "\"textSize\":\"extraLarge\"", "\"flowers\":false", "\"greetingName\":\"Maa\"",
        )) {
            assertTrue("missing $fragment in $json", json.contains(fragment))
        }
    }

    @Test fun unknownFieldsIgnored() = runTest {
        val json = """
            {
              "version": 1, "future": { "nested": [1, 2] }, "theme": "dark",
              "apps": [ { "package": "com.example.ludo", "label": "Ludo", "pinned": true } ],
              "youtube": [ { "id": "a1", "label": "Yoga", "type": "channel", "url": "u", "thumb": "x" } ],
              "appearance": { "colour": "plum", "textSize": "large", "flowers": true, "greetingName": "", "font": "x" }
            }
        """.trimIndent()
        val config = read(json)
        assertEquals(listOf(AppEntry("com.example.ludo", "Ludo")), config.apps)
        assertEquals("Yoga", config.youtube.single().label)
        assertEquals(AccentColour.Plum, config.appearance.colour)
    }

    @Test fun unknownEnumValuesAndNullsFallBackPerField() = runTest {
        val json = """
            {
              "apps": null,
              "youtube": [ { "id": "a1", "label": "X", "type": "livestream", "url": "u" } ],
              "appearance": { "colour": "green", "textSize": "huge", "flowers": false }
            }
        """.trimIndent()
        val config = read(json)
        assertTrue(config.apps.isEmpty())
        assertEquals(YouTubeType.Channel, config.youtube.single().type)
        assertEquals(Appearance(flowers = false), config.appearance)
    }

    @Test fun corruptFilesFallBackToDefaults() = runTest {
        val corrupt = listOf(
            "",
            "   ",
            "{",
            "not json",
            "null",
            "[]",
            "{\"apps\": [ {\"label\": \"no package\"} ]}",
            "{\"apps\": \"oops\"}",
            "{\"version\": \"one\"}",
        )
        for (text in corrupt) {
            assertEquals(text, LauncherConfig(), read(text))
        }
        val binary = byteArrayOf(0x00, 0xFF.toByte(), 0x7B, 0xC3.toByte(), 0x28)
        assertEquals(LauncherConfig(), ConfigSerializer.readFrom(ByteArrayInputStream(binary)))
    }

    @Test fun sanitizeRepairsInconsistentData() = runTest {
        val json = """
            {
              "apps": [
                { "package": "com.a", "label": "  " },
                { "package": "com.a", "label": "dup" },
                { "package": "com.google.android.youtube" },
                { "package": "" },
                { "package": "com.b" }, { "package": "com.c" }, { "package": "com.d" },
                { "package": "com.e" }, { "package": "com.f" }
              ],
              "youtube": [
                { "id": "x" }, { "id": "x" }, { "id": "" }, { "id": "d" }, { "id": "e" }, { "id": "f" }, { "id": "g" }
              ]
            }
        """.trimIndent()
        val config = read(json)
        assertEquals(listOf("com.a", "com.b", "com.c", "com.d", "com.e"), config.apps.map { it.packageName })
        assertNull(config.apps.first().label)
        assertEquals(7, config.youtube.size)
        val tooMany = LauncherConfig(youtube = List(LauncherConfig.MAX_YOUTUBE_TILES + 3) { YouTubeEntry() })
        assertEquals(LauncherConfig.MAX_YOUTUBE_TILES, tooMany.sanitized().youtube.size)
        val ids = config.youtube.map { it.id }
        assertEquals(ids.size, ids.toSet().size)
        assertTrue(ids.none { it.isBlank() })
        assertEquals("x", ids.first())
    }
}
