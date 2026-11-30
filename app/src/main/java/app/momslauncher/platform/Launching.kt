package app.momslauncher.platform

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.DocumentsContract
import android.provider.Settings
import android.util.Log
import androidx.core.net.toUri
import app.momslauncher.data.LauncherConfig

/**
 * Starts other apps. Every method catches failures, logs them and returns false; nothing here
 * ever shows UI on failure (PRD 6.3).
 */
class Launching(context: Context) {

    private val appContext = context.applicationContext
    private val pm = appContext.packageManager

    fun launchApp(packageName: String): Boolean {
        val intent = try {
            pm.getLaunchIntentForPackage(packageName)
        } catch (e: Exception) {
            Log.e(TAG, "Resolving $packageName failed", e)
            null
        }
        if (intent == null) {
            Log.w(TAG, "No launch intent for $packageName")
            return false
        }
        return start(intent.addFlags(Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED))
    }

    /** Opens [url] in the YouTube app, or in a browser if YouTube is missing (PRD 10.3). */
    fun launchYouTubeUrl(url: String): Boolean {
        val uri = url.toUri()
        val inApp = Intent(Intent.ACTION_VIEW, uri).setPackage(YOUTUBE)
        if (start(inApp, logNotFound = false)) return true
        return start(Intent(Intent.ACTION_VIEW, uri))
    }

    /**
     * Opens the YouTube app on its Home feed, or youtube.com in a browser if it is missing. The home
     * address is used rather than the app's launcher entry, which would only bring YouTube back
     * wherever it was left (a video, another tab).
     */
    fun openYouTubeApp(): Boolean {
        val home = "https://www.youtube.com/".toUri()
        return start(Intent(Intent.ACTION_VIEW, home).setPackage(YOUTUBE), logNotFound = false) ||
            launchApp(YOUTUBE) ||
            start(Intent(Intent.ACTION_VIEW, home))
    }

    fun openSettings(): Boolean = start(Intent(Settings.ACTION_SETTINGS))

    fun openPlayStore(): Boolean = launchApp(PLAY_STORE)

    fun hasFiles(): Boolean = filesIntent() != null

    fun openFiles(): Boolean = filesIntent()?.let { start(it) } ?: false

    fun openSoftwareUpdate(): Boolean =
        start(Intent(ACTION_SYSTEM_UPDATE_SETTINGS), logNotFound = false) || openSettings()

    fun openHomeSettings(): Boolean = start(Intent(Settings.ACTION_HOME_SETTINGS))

    /** The system file manager, trying the generic category first, then known packages. */
    private fun filesIntent(): Intent? {
        val candidates = buildList {
            add(Intent.makeMainSelectorActivity(Intent.ACTION_MAIN, Intent.CATEGORY_APP_FILES))
            for (pkg in FILE_MANAGERS) {
                try {
                    pm.getLaunchIntentForPackage(pkg)?.let(::add)
                } catch (_: Exception) {
                    // Treat as not installed.
                }
            }
            add(
                Intent(Intent.ACTION_VIEW).setDataAndType(
                    DocumentsContract.buildRootUri(EXTERNAL_STORAGE_AUTHORITY, "primary"),
                    DocumentsContract.Root.MIME_TYPE_ITEM,
                ),
            )
        }
        return candidates.firstOrNull { resolves(it) }
    }

    private fun resolves(intent: Intent): Boolean =
        try {
            @Suppress("DEPRECATION") // The ResolveInfoFlags overload needs API 33; minSdk is 30.
            pm.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY) != null
        } catch (_: Exception) {
            false
        }

    private fun start(intent: Intent, logNotFound: Boolean = true): Boolean =
        try {
            appContext.startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            true
        } catch (e: ActivityNotFoundException) {
            if (logNotFound) Log.w(TAG, "Nothing handles $intent")
            false
        } catch (e: Exception) {
            Log.e(TAG, "Starting $intent failed", e)
            false
        }

    companion object {
        private const val TAG = "Launching"
        const val YOUTUBE = LauncherConfig.YOUTUBE_PACKAGE
        const val PLAY_STORE = "com.android.vending"
        private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

        // Settings.ACTION_SYSTEM_UPDATE_SETTINGS is public only from API 36.1, but many older builds
        // (OxygenOS included) already handle this action; where nothing does, Settings opens instead.
        private const val ACTION_SYSTEM_UPDATE_SETTINGS = "android.settings.SYSTEM_UPDATE_SETTINGS"

        /** Also declared in the manifest's <queries> so they are visible to this app. */
        private val FILE_MANAGERS = listOf(
            "com.coloros.filemanager",
            "com.oneplus.filemanager",
            "com.google.android.apps.nbu.files",
            "com.google.android.documentsui",
            "com.android.documentsui",
        )
    }
}
