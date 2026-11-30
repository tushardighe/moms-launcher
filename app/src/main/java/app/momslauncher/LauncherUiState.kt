package app.momslauncher

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import app.momslauncher.data.LauncherConfig
import app.momslauncher.data.YouTubeEntry
import app.momslauncher.domain.LinkResult
import app.momslauncher.domain.SheetProblem
import app.momslauncher.platform.AppInfo

enum class Screen { Home, YouTube, Admin }

/** Everything the screens draw. Built by [LauncherViewModel]; screens never derive it themselves. */
@Immutable
data class LauncherUiState(
    /**
     * False until config and the apps her home screen shows (YouTube and the configured apps) are
     * in; the host draws only the ground until then.
     */
    val loaded: Boolean = false,
    val screen: Screen = Screen.Home,
    val config: LauncherConfig = LauncherConfig(),
    /**
     * Every launchable app, sorted by name, excluding this launcher, including YouTube. Briefly after
     * a cold start, before the full scan finishes, only YouTube and the configured apps.
     */
    val installedApps: List<AppInfo> = emptyList(),
    /** Her home tiles: YouTube first, then the configured apps that are installed, in admin order. */
    val homeTiles: List<HomeTile> = listOf(HomeTile.YouTube(icon = null)),
    /** Her YouTube tiles: only rows whose link validates, in admin order. */
    val youtubeTiles: List<YouTubeTile> = emptyList(),
    /** Admin "On her screen": every configured app, installed or not. */
    val adminApps: List<ConfiguredApp> = emptyList(),
    /** Admin "All apps on this tablet": [installedApps] without YouTube. */
    val pickableApps: List<AppInfo> = emptyList(),
    /** Admin YouTube rows with their validation result, in admin order. */
    val youtubeRows: List<YouTubeRow> = emptyList(),
    /** Whether Quick launch shows the Files button. */
    val filesAvailable: Boolean = false,
    /**
     * True when a usable sheet link is set: Home tiles and YouTube tiles then come from the sheet and
     * are read-only in admin.
     */
    val remoteManaged: Boolean = false,
    val remote: RemoteStatus = RemoteStatus(),
) {
    /** First-run hint on her home screen (PRD 10.5): shown while no apps are configured. */
    val showSetupHint: Boolean get() = config.apps.isEmpty()
    val canAddApp: Boolean get() = config.canAddApp
    val canAddYouTubeTile: Boolean get() = config.canAddYouTubeTile
}

@Immutable
sealed interface HomeTile {
    /** Stable key for lazy layouts and animations. */
    val key: String
    val label: String

    /**
     * Tile 1. [icon] is YouTube's own icon, or null when YouTube is not installed (draw a fallback).
     * [label] is the YouTube app's own name, or "YouTube" when it is not installed.
     */
    data class YouTube(val icon: ImageBitmap?, override val label: String = DEFAULT_LABEL) : HomeTile {
        override val key: String get() = LauncherConfig.YOUTUBE_PACKAGE

        companion object {
            const val DEFAULT_LABEL = "YouTube"
        }
    }

    /** [label] is the admin's rename if set, otherwise the app's own name. */
    data class App(val packageName: String, override val label: String, val icon: ImageBitmap) : HomeTile {
        override val key: String get() = packageName
    }
}

/**
 * A tile on her YouTube screen. [label] is shown exactly as typed. [image] is the tile's picture, or
 * null while it has not been fetched (the tile then draws its play badge).
 */
@Immutable
data class YouTubeTile(val id: String, val label: String, val url: String, val image: ImageBitmap? = null)

/**
 * A configured app as admin sees it. [customLabel] is the admin's rename or null; [label] is what
 * her tile shows (or the package name if the app is gone). [icon] is null when not installed.
 */
@Immutable
data class ConfiguredApp(
    val packageName: String,
    val customLabel: String?,
    val label: String,
    val icon: ImageBitmap?,
    val installed: Boolean,
)

/**
 * How the last read of the remote sheet went. [problems] lists rows that were skipped or, with
 * [RemoteError.RowErrors], the rows that stopped the sheet from being applied.
 */
@Immutable
data class RemoteStatus(
    val syncing: Boolean = false,
    val error: RemoteError? = null,
    val problems: List<SheetProblem> = emptyList(),
)

enum class RemoteError {
    /** The pasted text is not an https link. */
    BadLink,

    /** No connection or the server did not answer; the last good tiles stay. */
    Unreachable,

    /** The link answers with something that is not a sheet (not published, or the wrong link). */
    NotASheet,

    /** The sheet has no usable rows. */
    Empty,

    /** One or more rows have mistakes; nothing was changed. */
    RowErrors,
}

/** An admin YouTube row: the stored entry and the result of validating its link. */
@Immutable
data class YouTubeRow(val entry: YouTubeEntry, val link: LinkResult)
