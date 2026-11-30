package app.momslauncher.platform

import android.util.Log
import java.io.ByteArrayOutputStream
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

sealed interface FetchResult {
    data class Ok(val text: String) : FetchResult

    /** No connection, a timeout, or a server error: try again later. */
    data object Unreachable : FetchResult

    /** The address answered, but not with a sheet (a sign-in page, a missing page, a web page). */
    data object NotASheet : FetchResult
}

/** Downloads the remote configuration sheet. This is the app's only network call. */
object SheetFetcher {

    private const val TAG = "SheetFetcher"
    private const val TIMEOUT_MILLIS = 15_000
    private const val MAX_BYTES = 512 * 1024

    /** Blocking; call from a background thread. [url] must be https. */
    fun fetch(url: String): FetchResult {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MILLIS
                readTimeout = TIMEOUT_MILLIS
                useCaches = false
                instanceFollowRedirects = true
                setRequestProperty("Accept", "text/csv, text/plain")
                setRequestProperty("Cache-Control", "no-cache")
            }
            val code = connection.responseCode
            if (code in 500..599) return FetchResult.Unreachable
            if (code != HttpURLConnection.HTTP_OK) return FetchResult.NotASheet
            if (connection.contentType.orEmpty().contains("html", ignoreCase = true)) return FetchResult.NotASheet

            val bytes = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(8 * 1024)
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    bytes.write(buffer, 0, read)
                    if (bytes.size() > MAX_BYTES) return FetchResult.NotASheet
                }
            }
            val text = bytes.toByteArray().decodeToString()
            if (text.trimStart('\uFEFF', ' ', '\n', '\r', '\t').startsWith("<")) FetchResult.NotASheet else FetchResult.Ok(text)
        } catch (e: IOException) {
            Log.w(TAG, "Fetching the sheet failed: $e")
            FetchResult.Unreachable
        } catch (e: RuntimeException) {
            // A malformed address or a security refusal.
            Log.w(TAG, "Fetching the sheet was refused: $e")
            FetchResult.NotASheet
        } finally {
            connection?.disconnect()
        }
    }
}
