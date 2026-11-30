package app.momslauncher.platform

import android.content.Context
import android.graphics.BitmapFactory
import android.util.Log
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import app.momslauncher.domain.Thumbnails
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

/**
 * What one YouTube tile needs from the web. [key] identifies its picture in the cache; [pictureUrl]
 * is the admin's own picture (already checked to be https) or null; [pageUrl] is the tile's
 * normalized link; [needTitle] asks for YouTube's own title, for a tile without a label.
 */
data class ThumbnailRequest(
    val key: String,
    val pictureUrl: String?,
    val pageUrl: String,
    val needTitle: Boolean = false,
)

/**
 * Pictures and titles for her YouTube tiles. Each is downloaded once and kept as a file so it shows
 * without Wi-Fi; pictures are refreshed now and then. Anything that cannot be fetched is simply
 * absent, and the tile then draws without it.
 */
class ThumbnailStore(context: Context) {

    private val dir = File(context.applicationContext.filesDir, "thumbnails")
    private val mutex = Mutex()
    private val lastAttempt = HashMap<String, Long>()

    private val _images = MutableStateFlow<Map<String, ImageBitmap>>(emptyMap())
    private val _titles = MutableStateFlow<Map<String, String>>(emptyMap())

    /** Pictures by [ThumbnailRequest.key]. */
    val images: StateFlow<Map<String, ImageBitmap>> = _images.asStateFlow()

    /** YouTube's titles by [ThumbnailRequest.pageUrl], for the requests that asked for one. */
    val titles: StateFlow<Map<String, String>> = _titles.asStateFlow()

    /**
     * Makes [images] and [titles] hold what the requests need, as far as possible: first from the
     * saved files, then by downloading what is missing or old. Files for tiles that no longer exist
     * are deleted.
     */
    suspend fun ensure(requests: List<ThumbnailRequest>) = mutex.withLock {
        withContext(Dispatchers.IO) {
            try {
                dir.mkdirs()
                val imageFiles = requests.associate { it.key to File(dir, fileName(it.key)) }
                val titleFiles = requests.filter { it.needTitle }
                    .associate { it.pageUrl to File(dir, fileName(it.pageUrl) + TITLE_SUFFIX) }
                val wantedNames = (imageFiles.values + titleFiles.values).mapTo(HashSet()) { it.name }
                dir.listFiles()?.forEach { if (it.name !in wantedNames) it.delete() }

                var images = _images.value.filterKeys { it in imageFiles }
                for ((key, file) in imageFiles) {
                    if (key in images || !file.exists()) continue
                    decode(file.readBytes())?.let { images = images + (key to it) }
                }
                _images.value = images

                var titles = _titles.value.filterKeys { it in titleFiles }
                for ((url, file) in titleFiles) {
                    if (url in titles || !file.exists()) continue
                    file.readText().trim().takeIf { it.isNotEmpty() }?.let { titles = titles + (url to it) }
                }
                _titles.value = titles

                for (request in requests) {
                    ensureActive()
                    val page = PageSource(request.pageUrl)

                    val imageFile = imageFiles.getValue(request.key)
                    if (due(request.key, imageFile, REFRESH_MILLIS)) {
                        val bytes = download(request, page)
                        val image = bytes?.let(::decode)
                        if (bytes != null && image != null) {
                            save(imageFile, bytes)
                            images = images + (request.key to image)
                            _images.value = images
                        }
                    }

                    val titleFile = titleFiles[request.pageUrl]
                    if (titleFile != null && due(TITLE_PREFIX + request.pageUrl, titleFile, Long.MAX_VALUE)) {
                        val title = page.html()?.let(Thumbnails::ogTitle)
                        if (title != null) {
                            save(titleFile, title.encodeToByteArray())
                            titles = titles + (request.pageUrl to title)
                            _titles.value = titles
                        }
                    }
                }
            } catch (e: IOException) {
                Log.w(TAG, "Thumbnail cache failed: $e")
            }
        }
    }

    /** True if [file] is missing or older than [maxAge], and [attemptKey] was not tried recently. */
    private fun due(attemptKey: String, file: File, maxAge: Long): Boolean {
        val now = System.currentTimeMillis()
        if (file.exists() && now - file.lastModified() in 0 until maxAge) return false
        val tried = lastAttempt[attemptKey]
        if (tried != null && now - tried in 0 until RETRY_MILLIS) return false
        lastAttempt[attemptKey] = now
        return true
    }

    private fun save(file: File, bytes: ByteArray) {
        val temp = File(dir, file.name + ".tmp")
        temp.writeBytes(bytes)
        if (!temp.renameTo(file)) {
            file.delete()
            temp.renameTo(file)
        }
    }

    /** The tile's YouTube page, downloaded at most once however many things are read from it. */
    private inner class PageSource(private val url: String) {
        private var fetched = false
        private var html: String? = null

        fun html(): String? {
            if (!fetched) {
                fetched = true
                html = get(url, MAX_PAGE_BYTES, stopAfter = PAGE_MARKER)?.decodeToString()
            }
            return html
        }
    }

    /** The image bytes for [request], or null. Her own picture wins; if it fails, the automatic one is used. */
    private fun download(request: ThumbnailRequest, page: PageSource): ByteArray? {
        request.pictureUrl?.let { url -> getImage(url)?.let { return it } }
        Thumbnails.videoId(request.pageUrl)?.let { return videoThumbnail(it) }

        val preview = page.html()?.let(Thumbnails::ogImage) ?: return null
        // A playlist's preview is a small crop of its first video's thumbnail; fetch the full one.
        Thumbnails.videoIdFromThumbnail(preview)?.let { id -> videoThumbnail(id)?.let { return it } }
        return getImage(preview)
    }

    private fun videoThumbnail(videoId: String): ByteArray? =
        Thumbnails.videoThumbnailUrls(videoId).firstNotNullOfOrNull { getImage(it) }

    private fun getImage(url: String): ByteArray? = get(url, MAX_IMAGE_BYTES)?.takeIf { decodeBounds(it) }

    /** Downloads [url]. With [stopAfter], reading ends once that text has gone by (the rest is not needed). */
    private fun get(url: String, maxBytes: Int, stopAfter: String? = null): ByteArray? {
        var connection: HttpURLConnection? = null
        return try {
            connection = (URL(url).openConnection() as HttpURLConnection).apply {
                connectTimeout = TIMEOUT_MILLIS
                readTimeout = TIMEOUT_MILLIS
                instanceFollowRedirects = true
                // YouTube serves its full page, with the preview picture and title, to browsers.
                setRequestProperty("User-Agent", BROWSER_USER_AGENT)
                setRequestProperty("Accept-Language", "en")
                // Skips the cookie-consent page some countries get instead of the real page.
                if (url.startsWith("https://www.youtube.com/")) setRequestProperty("Cookie", "SOCS=CAI")
            }
            if (connection.responseCode != HttpURLConnection.HTTP_OK) return null
            val bytes = ByteArrayOutputStream()
            connection.inputStream.use { input ->
                val buffer = ByteArray(16 * 1024)
                var tail = ""
                var stopAt = Int.MAX_VALUE
                while (true) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    bytes.write(buffer, 0, read)
                    if (stopAfter != null && stopAt == Int.MAX_VALUE) {
                        // The marker may straddle two reads, so the end of the last one is kept.
                        val chunk = tail + String(buffer, 0, read, Charsets.ISO_8859_1)
                        // Read a little past the marker so the tag it sits in is complete.
                        if (chunk.contains(stopAfter, ignoreCase = true)) stopAt = bytes.size() + READ_PAST_MARKER
                        tail = chunk.takeLast(stopAfter.length)
                    }
                    if (bytes.size() >= stopAt) break
                    if (bytes.size() > maxBytes) return null
                }
            }
            bytes.toByteArray()
        } catch (e: IOException) {
            Log.w(TAG, "Fetching from the web failed: $e")
            null
        } catch (e: RuntimeException) {
            Log.w(TAG, "Fetching from the web was refused: $e")
            null
        } finally {
            connection?.disconnect()
        }
    }

    private fun decodeBounds(bytes: ByteArray): Boolean {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
        return options.outWidth > 0 && options.outHeight > 0
    }

    private fun decode(bytes: ByteArray): ImageBitmap? {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null
        var sample = 1
        while (maxOf(bounds.outWidth, bounds.outHeight) / sample > MAX_IMAGE_SIDE) sample *= 2
        val options = BitmapFactory.Options().apply { inSampleSize = sample }
        return try {
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)?.asImageBitmap()
        } catch (e: OutOfMemoryError) {
            Log.w(TAG, "Thumbnail too large to decode")
            null
        }
    }

    private fun fileName(key: String): String =
        MessageDigest.getInstance("SHA-256").digest(key.encodeToByteArray())
            .take(16).joinToString("") { "%02x".format(it) }

    private companion object {
        const val TAG = "ThumbnailStore"
        const val TIMEOUT_MILLIS = 15_000
        const val MAX_IMAGE_BYTES = 6 * 1024 * 1024
        const val MAX_PAGE_BYTES = 4 * 1024 * 1024
        const val MAX_IMAGE_SIDE = 1600
        const val REFRESH_MILLIS = 7L * 24 * 60 * 60 * 1000
        const val RETRY_MILLIS = 10L * 60 * 1000
        const val TITLE_SUFFIX = ".title"
        const val TITLE_PREFIX = "title:"
        // On YouTube the title tag comes just before the picture tag, and both may follow </head>.
        const val PAGE_MARKER = "og:image"
        const val READ_PAST_MARKER = 8 * 1024
        const val BROWSER_USER_AGENT =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) " +
                "Chrome/126.0.0.0 Safari/537.36"
    }
}
