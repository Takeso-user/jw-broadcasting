package pl.sergiuszmalcew.jwvideo.data

import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.HttpURLConnection
import java.net.URL
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.min

class ImageLoader {
    private val maxKb = min(
        (Runtime.getRuntime().maxMemory() / 1024L / 10L).toInt(),
        24 * 1024,
    )

    private val cache = object : LruCache<String, ImageBitmap>(maxKb.coerceAtLeast(4096)) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return ((value.width * value.height * 4L) / 1024L).toInt().coerceAtLeast(1)
        }
    }

    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ImageBitmap?>>()

    suspend fun load(url: String?, maxWidthPx: Int = 640): ImageBitmap? {
        if (url.isNullOrBlank()) return null
        val cacheKey = "$url#$maxWidthPx"
        cache.get(cacheKey)?.let { return it }

        val existing = inFlight[cacheKey]
        if (existing != null) {
            return existing.await()
        }

        val deferred = CompletableDeferred<ImageBitmap?>()
        val raced = inFlight.putIfAbsent(cacheKey, deferred)
        if (raced != null) {
            return raced.await()
        }

        try {
            val bitmap = withContext(Dispatchers.IO) {
                downloadAndDecode(url, maxWidthPx)
            }
            if (bitmap != null) {
                cache.put(cacheKey, bitmap)
            }
            deferred.complete(bitmap)
            return bitmap
        } catch (_: Throwable) {
            deferred.complete(null)
            return null
        } finally {
            inFlight.remove(cacheKey, deferred)
        }
    }

    private fun downloadAndDecode(url: String, maxWidthPx: Int): ImageBitmap? {
        val conn = (URL(url).openConnection() as HttpURLConnection).apply {
            requestMethod = "GET"
            connectTimeout = 10_000
            readTimeout = 15_000
            instanceFollowRedirects = true
        }
        val bytes = try {
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.use { it.readBytes() }
        } finally {
            conn.disconnect()
        }
        if (bytes.isEmpty()) return null

        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        if (bounds.outWidth <= 0 || bounds.outHeight <= 0) return null

        var sampleSize = 1
        while (bounds.outWidth / (sampleSize * 2) >= maxWidthPx) {
            sampleSize *= 2
        }

        val decodeOpts = BitmapFactory.Options().apply {
            inSampleSize = sampleSize
        }
        val bmp = BitmapFactory.decodeByteArray(bytes, 0, bytes.size, decodeOpts) ?: return null
        return bmp.asImageBitmap()
    }
}
