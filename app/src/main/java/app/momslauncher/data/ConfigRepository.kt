package app.momslauncher.data

import android.content.Context
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.dataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.retryWhen
import java.io.IOException

// Process-wide singleton: DataStore allows only one instance per file.
private val Context.configStore: DataStore<LauncherConfig> by dataStore(
    fileName = "launcher_config.json",
    serializer = ConfigSerializer,
    corruptionHandler = ReplaceFileCorruptionHandler { LauncherConfig() },
)

/** Reads and writes the launcher configuration. All changes save immediately. */
class ConfigRepository(context: Context) {

    private val store = context.applicationContext.configStore

    // A read error re-subscribes (with backoff) so later saves still come through. If nothing has
    // been read yet the defaults are shown meanwhile; otherwise the last good config stays on screen.
    val config: Flow<LauncherConfig> = flow {
        var hasValue = false
        emitAll(
            store.data
                .onEach { hasValue = true }
                .retryWhen { e, attempt ->
                    if (e !is IOException) return@retryWhen false
                    Log.e(TAG, "Reading config failed; retrying", e)
                    if (!hasValue) {
                        hasValue = true
                        emit(ConfigSerializer.defaultValue)
                    }
                    delay(RETRY_DELAY_MILLIS * (attempt + 1).coerceAtMost(MAX_BACKOFF_STEPS))
                    true
                },
        )
    }

    suspend fun update(transform: (LauncherConfig) -> LauncherConfig) {
        try {
            store.updateData { transform(it).sanitized() }
        } catch (e: IOException) {
            Log.e(TAG, "Saving config failed", e)
        }
    }

    private companion object {
        const val TAG = "ConfigRepository"
        const val RETRY_DELAY_MILLIS = 500L
        const val MAX_BACKOFF_STEPS = 10L
    }
}
