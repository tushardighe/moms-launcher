package app.momslauncher

import android.app.Application
import android.os.SystemClock
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import app.momslauncher.data.AccentColour
import app.momslauncher.data.AppEntry
import app.momslauncher.data.ConfigRepository
import app.momslauncher.data.LauncherConfig
import app.momslauncher.data.Remote
import app.momslauncher.data.TextSize
import app.momslauncher.data.YouTubeEntry
import app.momslauncher.data.YouTubeType
import app.momslauncher.data.newTileId
import app.momslauncher.domain.LaunchDebouncer
import app.momslauncher.domain.LinkResult
import app.momslauncher.domain.RemoteSheet
import androidx.compose.ui.graphics.ImageBitmap
import app.momslauncher.domain.SheetResult
import app.momslauncher.domain.Thumbnails
import app.momslauncher.domain.YouTubeLinks
import app.momslauncher.platform.ThumbnailRequest
import app.momslauncher.platform.ThumbnailStore
import app.momslauncher.platform.AppInfo
import app.momslauncher.platform.FetchResult
import app.momslauncher.platform.InstalledApps
import app.momslauncher.platform.Launching
import app.momslauncher.platform.SheetFetcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.withContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class LauncherViewModel(application: Application) : AndroidViewModel(application) {

    private val repository = ConfigRepository(application)
    private val installedApps = InstalledApps(application)
    private val launching = Launching(application)
    private val debouncer = LaunchDebouncer(clock = SystemClock::uptimeMillis)

    private val screen = MutableStateFlow(Screen.Home)
    private var backgroundedAt: Long? = null
    private var foregroundedAt = 0L

    /** The link last read and when (elapsed realtime), to space out automatic reads. */
    private var lastRemoteAttempt: Pair<String, Long>? = null

    // Re-checked whenever the app list changes, since a file manager may be installed or removed.
    private val filesAvailable = installedApps.apps
        .map { launching.hasFiles() }
        .onStart { emit(false) }
        .distinctUntilChanged()
        .flowOn(Dispatchers.Default)

    // Her home screen needs only YouTube and the configured apps. Until the full catalogue scan (which
    // renders every app's icon, for admin) is done, those few are looked up directly so the home
    // screen can draw within the cold-start budget (PRD 10.6).
    @OptIn(ExperimentalCoroutinesApi::class)
    private val knownApps: Flow<List<AppInfo>?> = installedApps.loaded.flatMapLatest { scanned ->
        if (scanned) {
            installedApps.apps
        } else {
            repository.config
                .map { config -> config.apps.map { it.packageName } + LauncherConfig.YOUTUBE_PACKAGE }
                .distinctUntilChanged()
                .mapLatest { packages -> installedApps.resolve(packages) }
                .onStart<List<AppInfo>?> { emit(null) }
        }
    }

    private val thumbnails = ThumbnailStore(application)
    private val thumbnailRetry = MutableStateFlow(0)
    private val remoteStatus = MutableStateFlow(RemoteStatus())
    private val foreground = MutableStateFlow(false)
    private val syncMutex = Mutex()

    val uiState: StateFlow<LauncherUiState> = combine(
        repository.config,
        knownApps,
        screen,
        filesAvailable,
        combine(remoteStatus, thumbnails.images, thumbnails.titles, ::Triple),
    ) { config, apps, screen, files, (remote, images, titles) ->
        buildState(config, apps.orEmpty(), apps != null, screen, files, remote, images, titles)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, LauncherUiState())

    init {
        // Pictures for her YouTube tiles: fetched when the tiles change, retried while she is around.
        viewModelScope.launch {
            combine(repository.config.map(::thumbnailRequests).distinctUntilChanged(), thumbnailRetry) { wanted, _ ->
                wanted
            }.collectLatest { thumbnails.ensure(it) }
        }
        // While the launcher is on screen, read the remote sheet now and then every few minutes.
        viewModelScope.launch {
            foreground.collectLatest { visible ->
                while (visible) {
                    // Its own job, so a read in progress is not dropped when she opens an app.
                    viewModelScope.launch { syncRemote() }
                    thumbnailRetry.update { it + 1 }
                    delay(REMOTE_SYNC_INTERVAL_MILLIS)
                }
            }
        }
    }

    // ---- Her screens. Every tap goes through the debouncer, including navigation, so a double
    // tap cannot land a second tap on whatever appears under the finger.

    fun onHomeTileYouTube() {
        if (!debouncer.tryAcquire()) return
        when (val tap = youTubeHomeTap(uiState.value.youtubeTiles)) {
            YouTubeHomeTap.OpenApp -> launching.openYouTubeApp()
            is YouTubeHomeTap.Play -> launching.launchYouTubeUrl(tap.url)
            YouTubeHomeTap.ShowScreen -> screen.value = Screen.YouTube
        }
    }

    fun onAppTile(packageName: String) {
        if (!debouncer.tryAcquire()) return
        launching.launchApp(packageName)
    }

    fun onYouTubeTile(id: String) {
        if (!debouncer.tryAcquire()) return
        uiState.value.youtubeTiles.firstOrNull { it.id == id }?.let { launching.launchYouTubeUrl(it.url) }
    }

    /**
     * For her on-screen buttons that only change what is shown (Previous, More): true if the tap
     * should count, false if it came too soon after another, such as the second half of a double tap.
     */
    fun tryTap(): Boolean = debouncer.tryAcquire()

    /** The Open YouTube button of her YouTube screen: the YouTube app itself, not a tile's link. */
    fun onOpenYouTube() {
        if (!debouncer.tryAcquire()) return
        launching.openYouTubeApp()
    }

    /** The on-screen Back button of her YouTube screen (debounced like a tile). */
    fun goHome() {
        if (!debouncer.tryAcquire()) return
        screen.value = Screen.Home
    }

    /** System-driven return to her home screen: Home press, system Back, long absence. */
    fun resetToHome() {
        screen.value = Screen.Home
    }

    fun openAdmin() {
        screen.value = Screen.Admin
        installedApps.refresh()
    }

    fun closeAdmin() {
        screen.value = Screen.Home
    }

    fun onBackgrounded() {
        foreground.value = false
        backgroundedAt = SystemClock.elapsedRealtime()
    }

    fun onForegrounded() {
        foreground.value = true
        foregroundedAt = SystemClock.elapsedRealtime()
        val since = backgroundedAt ?: return
        backgroundedAt = null
        // Her YouTube screen is kept however long a video played, so she can pick the next one.
        if (screen.value != Screen.YouTube && SystemClock.elapsedRealtime() - since > BACKGROUND_RESET_MILLIS) {
            resetToHome()
        }
    }

    /**
     * Home was pressed. Coming back from a video she started on her YouTube screen returns to that
     * screen; pressing Home while already looking at the launcher goes to her home screen.
     */
    fun onHomePressed() {
        val lookingAtLauncher =
            foreground.value && SystemClock.elapsedRealtime() - foregroundedAt > RETURN_GRACE_MILLIS
        if (screen.value == Screen.YouTube && !lookingAtLauncher) return
        resetToHome()
    }

    // ---- Admin: Home tiles

    fun addApp(packageName: String) = edit { config ->
        if (!config.canAddApp || packageName == LauncherConfig.YOUTUBE_PACKAGE ||
            config.apps.any { it.packageName == packageName }
        ) {
            config
        } else {
            config.copy(apps = config.apps + AppEntry(packageName))
        }
    }

    fun removeApp(packageName: String) = edit { config ->
        config.copy(apps = config.apps.filterNot { it.packageName == packageName })
    }

    /** Moves an app by [by] positions: -1 is Move up, +1 is Move down. Clamped at the ends. */
    fun moveApp(packageName: String, by: Int) = edit { config ->
        config.copy(apps = config.apps.moved(by) { it.packageName == packageName })
    }

    /** A null or blank [label] restores the app's own name. */
    fun renameApp(packageName: String, label: String?) = edit { config ->
        val clean = label?.trim()?.takeIf { it.isNotEmpty() }
        config.copy(apps = config.apps.map { if (it.packageName == packageName) it.copy(label = clean) else it })
    }

    // ---- Admin: YouTube tiles

    /** Appends an empty Channel row and returns its id, or null when six already exist. */
    fun addYouTubeTile(): String? {
        val current = uiState.value.config
        if (!current.canAddYouTubeTile) return null
        val id = newTileId(current.youtube.mapTo(HashSet()) { it.id })
        edit { config ->
            if (config.canAddYouTubeTile) config.copy(youtube = config.youtube + YouTubeEntry(id = id)) else config
        }
        return id
    }

    /**
     * Changes any of a row's fields; null leaves a field as it is. The link is stored as typed so
     * the field does not jump while the admin edits; call [commitYouTubeLink] when editing ends.
     */
    fun updateYouTubeTile(
        id: String,
        label: String? = null,
        type: YouTubeType? = null,
        url: String? = null,
    ) = editTile(id) { entry ->
        entry.copy(
            label = label ?: entry.label,
            type = type ?: entry.type,
            url = url ?: entry.url,
        )
    }

    /** Normalizes a row's stored link if it is valid (PRD 7.4 "normalize on save"). */
    fun commitYouTubeLink(id: String) = editTile(id) { entry ->
        val result = YouTubeLinks.parse(entry.type, entry.url)
        if (result is LinkResult.Valid) entry.copy(url = result.normalizedUrl) else entry
    }

    /** -1 is Move up, +1 is Move down. Clamped at the ends. */
    fun moveYouTubeTile(id: String, by: Int) = edit { config ->
        config.copy(youtube = config.youtube.moved(by) { it.id == id })
    }

    fun removeYouTubeTile(id: String) = edit { config ->
        config.copy(youtube = config.youtube.filterNot { it.id == id })
    }

    /** Launches the row's link exactly as her tile would. Does nothing if the link is invalid. */
    fun testYouTubeTile(id: String) {
        viewModelScope.launch {
            // A no-op update queues behind edits still being saved, so Test uses the latest link.
            repository.update { it }
            val entry = repository.config.first().youtube.firstOrNull { it.id == id } ?: return@launch
            val result = YouTubeLinks.parse(entry.type, entry.url)
            if (result is LinkResult.Valid) launching.launchYouTubeUrl(result.normalizedUrl)
        }
    }

    // ---- Admin: Appearance

    fun setColour(colour: AccentColour) = edit { it.copy(appearance = it.appearance.copy(colour = colour)) }

    fun setTextSize(size: TextSize) = edit { it.copy(appearance = it.appearance.copy(textSize = size)) }

    fun setFlowers(on: Boolean) = edit { it.copy(appearance = it.appearance.copy(flowers = on)) }

    fun setGreetingName(name: String) = edit { it.copy(appearance = it.appearance.copy(greetingName = name)) }

    // ---- Admin: Remote setup

    /** Stores the sheet link as typed. Call [syncRemoteNow] when editing ends. */
    fun setRemoteUrl(url: String) {
        remoteStatus.value = RemoteStatus()
        edit { it.copy(remote = Remote(url = url.trim())) }
    }

    /** Stops following the sheet. The tiles stay as they are and can be edited on the tablet again. */
    fun turnOffRemote() = setRemoteUrl("")

    /** Reads the sheet now, whatever the time since the last read. */
    fun syncRemoteNow() {
        viewModelScope.launch { syncRemote(force = true) }
    }

    /**
     * Reads the remote sheet and, if every row is fine, replaces her home apps and YouTube tiles with
     * it. On any failure the tiles stay exactly as they are. Skipped when a sync is already running
     * or (unless [force]) one ran within the last few minutes.
     */
    private suspend fun syncRemote(force: Boolean = false) {
        if (!syncMutex.tryLock()) return
        try {
            // A no-op update queues behind edits still being saved, so the latest link is used.
            repository.update { it }
            val url = repository.config.first().remote.url
            if (url.isBlank()) return
            val now = SystemClock.elapsedRealtime()
            val last = lastRemoteAttempt
            if (!force && last != null && last.first == url && now - last.second < REMOTE_SYNC_INTERVAL_MILLIS) return
            lastRemoteAttempt = url to now

            val address = RemoteSheet.fetchUrl(url)
            if (address == null) {
                remoteStatus.value = RemoteStatus(error = RemoteError.BadLink)
                return
            }
            remoteStatus.update { it.copy(syncing = true) }
            val status = when (val fetched = withContext(Dispatchers.IO) { SheetFetcher.fetch(address) }) {
                FetchResult.Unreachable -> RemoteStatus(error = RemoteError.Unreachable)
                FetchResult.NotASheet -> RemoteStatus(error = RemoteError.NotASheet)
                is FetchResult.Ok -> {
                    // App rows are matched by name, which needs the full list of installed apps.
                    installedApps.loaded.first { it }
                    val sheet = RemoteSheet.parse(fetched.text, appFinder(installedApps.apps.value))
                    when {
                        sheet.blocked -> RemoteStatus(error = RemoteError.RowErrors, problems = sheet.problems)
                        sheet.empty -> RemoteStatus(error = RemoteError.Empty, problems = sheet.problems)
                        else -> {
                            applySheet(url, sheet)
                            RemoteStatus(problems = sheet.problems)
                        }
                    }
                }
            }
            // The link may have been changed or cleared while this read was running.
            if (repository.config.first().remote.url == url) remoteStatus.value = status
        } finally {
            remoteStatus.update { it.copy(syncing = false) }
            syncMutex.unlock()
        }
    }

    private suspend fun applySheet(url: String, sheet: SheetResult) {
        // Never rearrange her YouTube tiles while she is looking at them; while a video plays is fine.
        combine(screen, foreground) { screen, visible -> screen != Screen.YouTube || !visible }.first { it }
        val syncedAt = System.currentTimeMillis()
        repository.update { config ->
            if (config.remote.url != url) {
                config
            } else {
                config.copy(apps = sheet.apps, youtube = sheet.youtube, remote = config.remote.copy(lastSynced = syncedAt))
            }
        }
    }

    // ---- Admin: Quick launch (not debounced; admin taps are deliberate)

    fun openSettings() { launching.openSettings() }

    fun openPlayStore() { launching.openPlayStore() }

    fun openFiles() { launching.openFiles() }

    fun openSoftwareUpdate() { launching.openSoftwareUpdate() }

    fun openHomeSettings() { launching.openHomeSettings() }

    /** Opens an app from the admin All apps list. */
    fun launchFromAdmin(packageName: String) { launching.launchApp(packageName) }

    /** Rescans installed apps (also done automatically on package broadcasts and admin entry). */
    fun refreshApps() = installedApps.refresh()

    override fun onCleared() {
        installedApps.close()
    }

    private fun edit(transform: (LauncherConfig) -> LauncherConfig) {
        // Launched on Main.immediate, so updates reach DataStore in call order.
        viewModelScope.launch { repository.update(transform) }
    }

    private fun editTile(id: String, transform: (YouTubeEntry) -> YouTubeEntry) = edit { config ->
        config.copy(youtube = config.youtube.map { if (it.id == id) transform(it) else it })
    }

    private companion object {
        const val BACKGROUND_RESET_MILLIS = 60_000L

        /** The Home press that brings the launcher back can arrive just after it becomes visible. */
        const val RETURN_GRACE_MILLIS = 1_500L
        const val REMOTE_SYNC_INTERVAL_MILLIS = 5 * 60_000L
    }
}

/** The pictures her YouTube tiles need: one for every row whose link is valid. */
internal fun thumbnailRequests(config: LauncherConfig): List<ThumbnailRequest> =
    config.youtube.mapNotNull { entry ->
        val link = YouTubeLinks.parse(entry.type, entry.url) as? LinkResult.Valid ?: return@mapNotNull null
        ThumbnailRequest(
            key = Thumbnails.key(entry.picture, link.normalizedUrl),
            pictureUrl = Thumbnails.pictureUrl(entry.picture),
            pageUrl = link.normalizedUrl,
            needTitle = entry.label.isBlank(),
        )
    }.distinctBy { it.key to it.needTitle }

/**
 * Finds an installed app for a sheet's App row: by package name, else by the name shown on the
 * tablet, ignoring case and extra spaces.
 */
internal fun appFinder(apps: List<AppInfo>): (String) -> String? {
    fun key(name: String) = name.trim().lowercase().replace(Regex("\\s+"), " ")
    val packages = apps.mapTo(HashSet()) { it.packageName }
    val byName = HashMap<String, String>()
    for (app in apps) byName.putIfAbsent(key(app.label), app.packageName)
    return { name -> name.trim().takeIf { it in packages } ?: byName[key(name)] }
}

private fun <T> List<T>.moved(by: Int, predicate: (T) -> Boolean): List<T> {
    val from = indexOfFirst(predicate)
    if (from < 0) return this
    val to = (from + by).coerceIn(0, lastIndex)
    if (to == from) return this
    return toMutableList().apply { add(to, removeAt(from)) }
}

/** What tapping her YouTube home tile does (PRD 6.2), by how many valid YouTube tiles exist. */
internal sealed interface YouTubeHomeTap {
    /** No tiles: open the YouTube app itself. */
    data object OpenApp : YouTubeHomeTap

    /** One tile: skip the YouTube screen and play it directly. */
    data class Play(val url: String) : YouTubeHomeTap

    /** Two or more: show her YouTube screen. */
    data object ShowScreen : YouTubeHomeTap
}

internal fun youTubeHomeTap(tiles: List<YouTubeTile>): YouTubeHomeTap = when (tiles.size) {
    0 -> YouTubeHomeTap.OpenApp
    1 -> YouTubeHomeTap.Play(tiles.single().url)
    else -> YouTubeHomeTap.ShowScreen
}

/**
 * Derives everything the screens draw. [apps] may be only the configured apps and YouTube while
 * the full scan is running; [appsLoaded] says whether [apps] can be trusted for her home screen.
 */
internal fun buildState(
    config: LauncherConfig,
    apps: List<AppInfo>,
    appsLoaded: Boolean,
    screen: Screen,
    filesAvailable: Boolean,
    remote: RemoteStatus = RemoteStatus(),
    thumbnails: Map<String, ImageBitmap> = emptyMap(),
    titles: Map<String, String> = emptyMap(),
): LauncherUiState {
    val byPackage = apps.associateBy { it.packageName }
    val youtubeApp = byPackage[LauncherConfig.YOUTUBE_PACKAGE]

    val homeTiles = buildList {
        add(HomeTile.YouTube(icon = youtubeApp?.icon, label = youtubeApp?.label ?: HomeTile.YouTube.DEFAULT_LABEL))
        for (entry in config.apps) {
            val app = byPackage[entry.packageName] ?: continue
            add(HomeTile.App(app.packageName, entry.label ?: app.label, app.icon))
        }
    }

    val youtubeRows = config.youtube.map { YouTubeRow(it, YouTubeLinks.parse(it.type, it.url)) }
    val youtubeTiles = youtubeRows.mapNotNull { row ->
        val link = row.link as? LinkResult.Valid ?: return@mapNotNull null
        YouTubeTile(
            id = row.entry.id,
            // Without a label of her own, the tile shows YouTube's title once it has been fetched.
            label = row.entry.label.ifBlank { titles[link.normalizedUrl].orEmpty() },
            url = link.normalizedUrl,
            image = thumbnails[Thumbnails.key(row.entry.picture, link.normalizedUrl)],
        )
    }

    val adminApps = config.apps.map { entry ->
        val app = byPackage[entry.packageName]
        ConfiguredApp(
            packageName = entry.packageName,
            customLabel = entry.label,
            label = entry.label ?: app?.label ?: entry.packageName,
            icon = app?.icon,
            installed = app != null,
        )
    }

    // The YouTube screen only exists with two or more tiles; fall back if that stops being true.
    val effectiveScreen = if (screen == Screen.YouTube && youtubeTiles.size < 2) Screen.Home else screen

    return LauncherUiState(
        loaded = appsLoaded,
        screen = effectiveScreen,
        config = config,
        installedApps = apps,
        homeTiles = homeTiles,
        youtubeTiles = youtubeTiles,
        adminApps = adminApps,
        pickableApps = apps.filter { it.packageName != LauncherConfig.YOUTUBE_PACKAGE },
        youtubeRows = youtubeRows,
        filesAvailable = filesAvailable,
        remoteManaged = RemoteSheet.fetchUrl(config.remote.url) != null,
        remote = remote,
    )
}
