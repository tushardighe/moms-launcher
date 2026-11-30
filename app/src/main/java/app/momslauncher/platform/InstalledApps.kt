package app.momslauncher.platform

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ResolveInfo
import android.util.Log
import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.cancel
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min
import kotlin.math.roundToInt

/** A launchable app. [label] is in the device language; [icon] is pre-rendered off the main thread. */
@Immutable
data class AppInfo(
    val packageName: String,
    val label: String,
    val icon: ImageBitmap,
)

/**
 * Every launchable app on the tablet (ACTION_MAIN / CATEGORY_LAUNCHER), sorted by name, excluding
 * this launcher. YouTube is included; consumers filter it where the PRD says so.
 * Loads on a background thread and reloads on package and locale broadcasts. Call [close] when done.
 */
class InstalledApps(context: Context) : AutoCloseable {

    private val appContext = context.applicationContext
    private val pm = appContext.packageManager
    private val ownPackage = appContext.packageName
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private val requests = Channel<Unit>(Channel.CONFLATED)
    private val iconCache = ConcurrentHashMap<String, ImageBitmap>()

    // Render icons at the size her tiles draw them (84 mockup px), so they stay sharp.
    private val iconSizePx: Int = run {
        val m = appContext.resources.displayMetrics
        (min(m.widthPixels, m.heightPixels) / 890f * 84f).roundToInt().coerceIn(96, 320)
    }

    private val _apps = MutableStateFlow<List<AppInfo>>(emptyList())
    val apps: StateFlow<List<AppInfo>> = _apps.asStateFlow()

    private val _loaded = MutableStateFlow(false)

    /** False until the first scan has finished; [apps] is empty until then. */
    val loaded: StateFlow<Boolean> = _loaded.asStateFlow()

    private val receiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            intent.data?.schemeSpecificPart?.let { iconCache.remove(it) }
            refresh()
        }
    }

    init {
        scope.launch {
            for (request in requests) {
                try {
                    _apps.value = scan()
                } catch (e: Exception) {
                    Log.e(TAG, "Scanning installed apps failed", e)
                } finally {
                    _loaded.value = true
                }
            }
        }
        val packageFilter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addAction(Intent.ACTION_PACKAGE_REPLACED)
            addDataScheme("package")
        }
        val otherFilter = IntentFilter().apply {
            addAction(Intent.ACTION_LOCALE_CHANGED)
            addAction(Intent.ACTION_PACKAGES_SUSPENDED)
            addAction(Intent.ACTION_PACKAGES_UNSUSPENDED)
            addAction(Intent.ACTION_EXTERNAL_APPLICATIONS_AVAILABLE)
        }
        // System broadcasts still reach a not-exported receiver.
        ContextCompat.registerReceiver(appContext, receiver, packageFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        ContextCompat.registerReceiver(appContext, receiver, otherFilter, ContextCompat.RECEIVER_NOT_EXPORTED)
        refresh()
    }

    /** Requests a rescan. Requests made while one is running coalesce into one more scan. */
    fun refresh() {
        requests.trySend(Unit)
    }

    /**
     * Looks up just [packages] (skipping any that are not launchable), unsorted. Cheap enough to run
     * before the full scan so her home screen can draw at once; icons go into the shared cache.
     * Runs on the IO pool so it does not queue behind the full scan's icon work on Default.
     */
    suspend fun resolve(packages: Collection<String>): List<AppInfo> = withContext(Dispatchers.IO) {
        packages
            .filter { it != ownPackage }
            .map { pkg -> async { launcherActivity(pkg)?.let(::toAppInfo) } }
            .awaitAll()
            .filterNotNull()
    }

    override fun close() {
        try {
            appContext.unregisterReceiver(receiver)
        } catch (_: IllegalArgumentException) {
            // Already unregistered.
        }
        requests.close()
        scope.cancel()
    }

    private suspend fun scan(): List<AppInfo> {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        @Suppress("DEPRECATION") // The ResolveInfoFlags overload needs API 33; minSdk is 30.
        val activities = pm.queryIntentActivities(intent, 0)
            .filter { it.activityInfo.packageName != ownPackage }
            .distinctBy { it.activityInfo.packageName }

        val collator = Collator.getInstance()
        return coroutineScope {
            activities.map { info -> async { toAppInfo(info) } }.awaitAll()
        }.filterNotNull().sortedWith { a, b -> collator.compare(a.label, b.label) }
    }

    private fun launcherActivity(pkg: String): ResolveInfo? =
        try {
            val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER).setPackage(pkg)
            @Suppress("DEPRECATION") // The ResolveInfoFlags overload needs API 33; minSdk is 30.
            pm.queryIntentActivities(intent, 0).firstOrNull()
        } catch (e: Exception) {
            Log.w(TAG, "Resolving $pkg failed", e)
            null
        }

    private fun toAppInfo(info: ResolveInfo): AppInfo? {
        val pkg = info.activityInfo.packageName
        return try {
            val label = info.loadLabel(pm).toString().trim().ifEmpty { pkg }
            val icon = iconCache.getOrPut(pkg) {
                info.loadIcon(pm).toBitmap(iconSizePx, iconSizePx).asImageBitmap()
            }
            AppInfo(pkg, label, icon)
        } catch (e: Exception) {
            // A package being uninstalled mid-scan can throw; skip it.
            Log.w(TAG, "Skipping $pkg", e)
            null
        }
    }

    private companion object {
        const val TAG = "InstalledApps"
    }
}
