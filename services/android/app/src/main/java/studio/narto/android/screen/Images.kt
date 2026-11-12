package studio.narto.android.screen

import android.graphics.BitmapFactory
import android.widget.ImageView
import okhttp3.OkHttpClient
import okhttp3.Request
import studio.narto.android.source.Policy
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import android.util.LruCache
import java.util.concurrent.atomic.AtomicLong

class Images(private val preview: ((String, ImageView) -> Unit)? = null) {
    private var fetch: (String) -> android.graphics.Bitmap? = ::download
    internal constructor(fetch: (String) -> android.graphics.Bitmap?) : this() { this.fetch = fetch }
    private val threads = Executors.newFixedThreadPool(3)
    private val http = OkHttpClient.Builder().followRedirects(false).callTimeout(10, TimeUnit.SECONDS).build()
    private val cache = object : LruCache<String, android.graphics.Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: android.graphics.Bitmap) = value.byteCount
    }
    @Volatile private var closed = false
    private val revision = AtomicLong()
    fun invalidate() = synchronized(cache) { revision.incrementAndGet(); cache.evictAll() }
    fun load(url: String, view: ImageView) {
        if (closed) return
        if (preview != null) { preview.invoke(url, view); return }
        if (!Policy.poster(url)) return
        val expected = revision.get()
        view.tag = url
        cache.get(url)?.let { view.setImageBitmap(it); return }
        threads.execute {
            try {
                val bitmap = fetch(url) ?: return@execute
                synchronized(cache) {
                    if (closed || expected != revision.get()) return@execute
                    cache.put(url, bitmap)
                }
                view.post { if (!closed && expected == revision.get() && view.tag == url) view.setImageBitmap(bitmap) }
            } catch (_: Exception) { /* Retain the local poster placeholder when unavailable. */ }
        }
    }
    private fun download(url: String): android.graphics.Bitmap? = http.newCall(Request.Builder().url(url).build()).execute().use {
        if (!it.isSuccessful) return null
        val source = it.body?.source() ?: return null
        source.request(2L * 1024 * 1024 + 1)
        if (source.buffer.size > 2L * 1024 * 1024) return null
        val bytes = source.buffer.readByteArray()
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        val options = BitmapFactory.Options().apply {
            inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 512)
        }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
    }
    fun close() { closed = true; threads.shutdownNow(); cache.evictAll() }
}
