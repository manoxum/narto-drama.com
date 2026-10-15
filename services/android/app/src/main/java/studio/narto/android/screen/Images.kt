package studio.narto.android.screen

import android.graphics.BitmapFactory
import android.widget.ImageView
import okhttp3.OkHttpClient
import okhttp3.Request
import studio.narto.android.source.Policy
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import android.util.LruCache

class Images(private val preview: ((String, ImageView) -> Unit)? = null) {
    private val threads = Executors.newFixedThreadPool(3)
    private val http = OkHttpClient.Builder().followRedirects(false).callTimeout(10, TimeUnit.SECONDS).build()
    private val cache = object : LruCache<String, android.graphics.Bitmap>(8 * 1024 * 1024) {
        override fun sizeOf(key: String, value: android.graphics.Bitmap) = value.byteCount
    }
    @Volatile private var closed = false
    fun load(url: String, view: ImageView) {
        if (closed) return
        if (preview != null) { preview.invoke(url, view); return }
        if (!Policy.poster(url)) return
        view.tag = url
        cache.get(url)?.let { view.setImageBitmap(it); return }
        threads.execute {
            try {
                val bitmap = http.newCall(Request.Builder().url(url).build()).execute().use {
                    if (!it.isSuccessful) return@execute
                    val source = it.body?.source() ?: return@execute
                    source.request(2L * 1024 * 1024 + 1)
                    if (source.buffer.size > 2L * 1024 * 1024) return@execute
                    val bytes = source.buffer.readByteArray()
                    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
                    val options = BitmapFactory.Options().apply {
                        inSampleSize = maxOf(1, maxOf(bounds.outWidth, bounds.outHeight) / 512)
                    }
                    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, options)
                } ?: return@execute
                cache.put(url, bitmap)
                view.post { if (!closed && view.tag == url) view.setImageBitmap(bitmap) }
            } catch (_: Exception) { /* Retain the local poster placeholder when unavailable. */ }
        }
    }
    fun close() { closed = true; threads.shutdownNow(); cache.evictAll() }
}
