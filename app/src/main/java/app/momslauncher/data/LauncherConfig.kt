package app.momslauncher.data

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

/** The single persisted configuration document (PRD 10.4). */
@Serializable
data class LauncherConfig(
    val version: Int = CURRENT_VERSION,
    val apps: List<AppEntry> = emptyList(),
    val youtube: List<YouTubeEntry> = emptyList(),
    val appearance: Appearance = Appearance(),
    val remote: Remote = Remote(),
) {
    val canAddApp: Boolean get() = apps.size < MAX_APPS
    val canAddYouTubeTile: Boolean get() = youtube.size < MAX_YOUTUBE_TILES

    companion object {
        const val CURRENT_VERSION = 1

        /** Apps besides the fixed YouTube tile. */
        const val MAX_APPS = 5

        /** Her YouTube screen shows six at a time; more than six are spread over pages. */
        const val MAX_YOUTUBE_TILES = 30
        const val YOUTUBE_PACKAGE = "com.google.android.youtube"
    }
}

/** An app chosen for her home screen. A null [label] means "use the app's own name". */
@Serializable
data class AppEntry(
    @SerialName("package") val packageName: String,
    val label: String? = null,
)

/**
 * A YouTube tile. [url] holds what the admin entered; it is normalized once it validates.
 * [picture] is an optional link to the admin's own image for the tile; blank means the picture is
 * taken from YouTube.
 */
@Serializable
data class YouTubeEntry(
    val id: String = "",
    val label: String = "",
    val type: YouTubeType = YouTubeType.Channel,
    val url: String = "",
    val picture: String = "",
)

@Serializable
enum class YouTubeType {
    @SerialName("channel") Channel,
    @SerialName("playlist") Playlist,
    @SerialName("video") Video,
}

@Serializable
data class Appearance(
    val colour: AccentColour = AccentColour.Rose,
    val textSize: TextSize = TextSize.Large,
    val flowers: Boolean = true,
    val greetingName: String = "",
)

/**
 * Remote setup: [url] is the sheet link as the admin pasted it (blank means off). [lastSynced] is
 * when the sheet was last read and applied, in epoch milliseconds, or 0 if never.
 */
@Serializable
data class Remote(
    val url: String = "",
    val lastSynced: Long = 0,
)

@Serializable
enum class AccentColour {
    @SerialName("rose") Rose,
    @SerialName("plum") Plum,
    @SerialName("lavender") Lavender,
}

@Serializable
enum class TextSize {
    @SerialName("large") Large,
    @SerialName("extraLarge") ExtraLarge,
}

/**
 * Repairs a decoded or edited config so the rest of the app can trust it: no blank or duplicate
 * packages, YouTube never listed as an ordinary app, limits respected, every YouTube tile has a
 * unique id, and blank custom labels mean "use the app's own name".
 */
fun LauncherConfig.sanitized(): LauncherConfig {
    val cleanApps = apps
        .filter { it.packageName.isNotBlank() && it.packageName != LauncherConfig.YOUTUBE_PACKAGE }
        .distinctBy { it.packageName }
        .take(LauncherConfig.MAX_APPS)
        .map { if (it.label != null && it.label.isBlank()) it.copy(label = null) else it }

    val seenIds = HashSet<String>()
    val cleanYouTube = youtube.take(LauncherConfig.MAX_YOUTUBE_TILES).map { entry ->
        val id = if (entry.id.isBlank() || entry.id in seenIds) newTileId(seenIds) else entry.id
        seenIds += id
        if (id == entry.id) entry else entry.copy(id = id)
    }

    return copy(version = LauncherConfig.CURRENT_VERSION, apps = cleanApps, youtube = cleanYouTube)
}

/** A short id that is not in [taken]. */
internal fun newTileId(taken: Set<String>): String {
    while (true) {
        val id = java.util.UUID.randomUUID().toString().take(8)
        if (id !in taken) return id
    }
}
