package app.momslauncher.data

import androidx.datastore.core.Serializer
import kotlinx.serialization.json.Json
import java.io.InputStream
import java.io.OutputStream

/**
 * JSON serializer for the DataStore file. Unknown fields are ignored, unknown enum values fall
 * back to their defaults, and anything unreadable yields the default config instead of throwing.
 */
object ConfigSerializer : Serializer<LauncherConfig> {

    private val json = Json {
        ignoreUnknownKeys = true
        coerceInputValues = true
        encodeDefaults = true
        explicitNulls = true
    }

    override val defaultValue: LauncherConfig = LauncherConfig()

    fun decode(text: String): LauncherConfig =
        try {
            json.decodeFromString(LauncherConfig.serializer(), text).sanitized()
        } catch (_: IllegalArgumentException) {
            // SerializationException is an IllegalArgumentException; covers malformed JSON too.
            defaultValue
        }

    fun encode(config: LauncherConfig): String =
        json.encodeToString(LauncherConfig.serializer(), config)

    override suspend fun readFrom(input: InputStream): LauncherConfig =
        decode(input.readBytes().decodeToString())

    override suspend fun writeTo(t: LauncherConfig, output: OutputStream) {
        output.write(encode(t).encodeToByteArray())
    }
}
