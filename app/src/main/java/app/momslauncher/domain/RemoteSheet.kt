package app.momslauncher.domain

import app.momslauncher.data.AppEntry
import app.momslauncher.data.LauncherConfig
import app.momslauncher.data.YouTubeEntry
import app.momslauncher.data.YouTubeType
import java.net.URI
import java.net.URISyntaxException

/** What is wrong with one row of the sheet. [row] is the row number as the sheet shows it (1-based). */
data class SheetProblem(val row: Int, val kind: SheetProblemKind)

enum class SheetProblemKind(val blocking: Boolean) {
    /** The first column is not App, Channel, Playlist or Video, and the row holds no YouTube link. */
    UnknownType(blocking = true),

    /** A Channel or Playlist row whose link is not an accepted YouTube link. */
    BadLink(blocking = true),

    /** An App row that names no app. */
    MissingApp(blocking = true),

    /** An App row naming an app that is not on the tablet. Skipped; the other rows still apply. */
    AppNotFound(blocking = false),

    /** More than five App rows. The extra row is skipped. */
    TooManyApps(blocking = false),

    /** More than six Channel and Playlist rows. The extra row is skipped. */
    TooManyYouTube(blocking = false),

    /** The Picture column is not an https link. The tile is kept and uses YouTube's picture. */
    BadPicture(blocking = false),
}

/** The tiles a sheet describes. Apply it only when [usable]. */
data class SheetResult(
    val apps: List<AppEntry>,
    val youtube: List<YouTubeEntry>,
    val problems: List<SheetProblem>,
) {
    val blocked: Boolean get() = problems.any { it.kind.blocking }

    /** A sheet with nothing in it is treated as a mistake, so her screen never empties by accident. */
    val empty: Boolean get() = apps.isEmpty() && youtube.isEmpty()
    val usable: Boolean get() = !blocked && !empty
}

/**
 * The remote configuration sheet: one row per tile, three columns and an optional fourth.
 *
 *     Type      Label          Link or app                        Picture
 *     App                      WhatsApp
 *     App       Photos         Google Photos
 *     Channel   Bhajans        youtube.com/@name
 *     Playlist  Old songs      youtube.com/watch?v=...&list=...   https://example.com/singer.jpg
 *
 * A Channel, Playlist or Video row without a label shows YouTube's own title. Picture, on those rows, is a link to an image to show on the tile instead of the
 * one taken from YouTube.
 * App rows name an app by the name shown on the tablet (or its package name); the label is an
 * optional rename. Rows keep their order. A header row, blank rows and rows starting with # are
 * ignored.
 */
object RemoteSheet {

    private val APP_WORDS = setOf("app", "apps", "ऐप")
    private val CHANNEL_WORDS = setOf("channel", "चैनल")
    private val PLAYLIST_WORDS = setOf("playlist", "प्लेलिस्ट")
    private val VIDEO_WORDS = setOf("video", "वीडियो")
    private val HEADER_WORDS = setOf("type", "प्रकार")
    private val PACKAGE_NAME = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z0-9_]+)+")
    private val HAS_SCHEME = Regex("^[A-Za-z][A-Za-z0-9+.-]*://")
    private val SHEET_ID = Regex("[A-Za-z0-9_-]+")
    private val GID = Regex("gid=([0-9]+)")

    /**
     * [findApp] turns an app name or package name into the package of an installed app, or null.
     */
    fun parse(csv: String, findApp: (String) -> String?): SheetResult {
        val apps = ArrayList<AppEntry>()
        val youtube = ArrayList<YouTubeEntry>()
        val problems = ArrayList<SheetProblem>()

        parseCsv(csv).forEachIndexed { index, cells ->
            val row = index + 1
            val type = cells.getOrElse(0) { "" }.trim()
            val label = cells.getOrElse(1) { "" }.trim()
            val target = cells.getOrElse(2) { "" }.trim()
            if (type.isEmpty() && label.isEmpty() && target.isEmpty()) return@forEachIndexed
            if (type.startsWith("#")) return@forEachIndexed
            val word = type.lowercase()
            if (word in HEADER_WORDS) return@forEachIndexed

            if (word in APP_WORDS) {
                val name = target.ifEmpty { label }
                if (name.isEmpty()) {
                    problems += SheetProblem(row, SheetProblemKind.MissingApp)
                    return@forEachIndexed
                }
                val pkg = findApp(name) ?: name.takeIf { PACKAGE_NAME.matches(it) }
                when {
                    pkg == null -> problems += SheetProblem(row, SheetProblemKind.AppNotFound)
                    // YouTube is always her first tile; a duplicate row changes nothing.
                    pkg == LauncherConfig.YOUTUBE_PACKAGE || apps.any { it.packageName == pkg } -> Unit
                    apps.size >= LauncherConfig.MAX_APPS -> problems += SheetProblem(row, SheetProblemKind.TooManyApps)
                    else -> apps += AppEntry(pkg, label.takeIf { target.isNotEmpty() && it.isNotEmpty() && it != name })
                }
                return@forEachIndexed
            }

            val stated = when (word) {
                in CHANNEL_WORDS -> YouTubeType.Channel
                in PLAYLIST_WORDS -> YouTubeType.Playlist
                in VIDEO_WORDS -> YouTubeType.Video
                else -> null
            }
            // The link decides the type, so a row marked Channel that holds a playlist link still works.
            // Only a row marked Video plays a single video from a link that also names a playlist.
            val order = if (stated == YouTubeType.Video) {
                listOf(YouTubeType.Video, YouTubeType.Playlist, YouTubeType.Channel)
            } else {
                listOf(YouTubeType.Channel, YouTubeType.Playlist, YouTubeType.Video)
            }
            val match = order.firstNotNullOfOrNull { candidate ->
                (YouTubeLinks.parse(candidate, target) as? LinkResult.Valid)?.let { candidate to it }
            }
            when {
                match == null -> problems += SheetProblem(
                    row,
                    if (stated == null) SheetProblemKind.UnknownType else SheetProblemKind.BadLink,
                )
                youtube.size >= LauncherConfig.MAX_YOUTUBE_TILES ->
                    problems += SheetProblem(row, SheetProblemKind.TooManyYouTube)
                else -> {
                    val picture = cells.getOrElse(3) { "" }.trim()
                    val usable = picture.isEmpty() || Thumbnails.pictureUrl(picture) != null
                    if (!usable) problems += SheetProblem(row, SheetProblemKind.BadPicture)
                    youtube += YouTubeEntry(
                        id = "sheet-${youtube.size + 1}",
                        label = label,
                        type = match.first,
                        url = match.second.normalizedUrl,
                        picture = if (usable) picture else "",
                    )
                }
            }
        }
        return SheetResult(apps, youtube, problems)
    }

    /**
     * The address to download for the link the admin pasted, or null if it cannot be used. Only
     * https is accepted. Google Sheets links are turned into their CSV form: a "Publish to web" link
     * of any format, or the ordinary sheet link (which works when the sheet is shared with "anyone
     * with the link").
     */
    fun fetchUrl(raw: String): String? {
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

        if (host == "docs.google.com") {
            val segments = (uri.rawPath ?: "").split('/').filter { it.isNotEmpty() }
            val gid = GID.find(uri.rawQuery ?: "")?.groupValues?.get(1)
                ?: GID.find(uri.rawFragment ?: "")?.groupValues?.get(1)
            if (segments.size >= 3 && segments[0] == "spreadsheets" && segments[1] == "d") {
                val base = "https://docs.google.com/spreadsheets/d"
                if (segments[2] == "e" && segments.size >= 4 && SHEET_ID.matches(segments[3])) {
                    val tab = if (gid != null) "gid=$gid&single=true&" else ""
                    return "$base/e/${segments[3]}/pub?${tab}output=csv"
                }
                if (segments[2] != "e" && SHEET_ID.matches(segments[2])) {
                    val tab = if (gid != null) "&gid=$gid" else ""
                    return "$base/${segments[2]}/export?format=csv$tab"
                }
            }
        }
        return uri.toString()
    }

    /** RFC 4180 CSV: quoted cells may hold commas, line breaks and doubled quotes. */
    internal fun parseCsv(text: String): List<List<String>> {
        val rows = ArrayList<List<String>>()
        var row = ArrayList<String>()
        val cell = StringBuilder()
        var quoted = false
        var i = if (text.startsWith('\uFEFF')) 1 else 0
        while (i < text.length) {
            val c = text[i]
            when {
                quoted && c == '"' && i + 1 < text.length && text[i + 1] == '"' -> {
                    cell.append('"')
                    i++
                }
                quoted && c == '"' -> quoted = false
                quoted -> cell.append(c)
                c == '"' -> quoted = true
                c == ',' -> {
                    row += cell.toString()
                    cell.setLength(0)
                }
                c == '\n' || c == '\r' -> {
                    if (c == '\r' && i + 1 < text.length && text[i + 1] == '\n') i++
                    row += cell.toString()
                    cell.setLength(0)
                    rows += row
                    row = ArrayList()
                }
                else -> cell.append(c)
            }
            i++
        }
        if (cell.isNotEmpty() || row.isNotEmpty()) {
            row += cell.toString()
            rows += row
        }
        return rows
    }
}
