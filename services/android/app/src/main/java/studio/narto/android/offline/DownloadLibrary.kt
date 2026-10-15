package studio.narto.android.offline

import android.os.Handler
import android.os.Looper
import studio.narto.android.model.Series
import studio.narto.android.storage.LocalDatabase
import java.util.concurrent.Executors

/** Reads local facts off the UI thread and coalesces worker progress updates. */
class DownloadLibrary(private val local: LocalDatabase, private val store: OfflineStore, private val deliver: (List<DownloadItem>?, Boolean) -> Unit) {
    private val jobs = Executors.newSingleThreadExecutor()
    private val main = Handler(Looper.getMainLooper())
    private var generation = 0
    private var closed = false
    private val stop = store.observe(::refresh)
    private val read = Runnable {
        val expected = generation
        jobs.execute {
            val result = runCatching {
                val entries = store.entries().filter { it.state != "expired" && !DownloadPolicy.expired(it.pinned, it.watchedAt, System.currentTimeMillis()) }
                val series = entries.map { it.slug }.distinct().associateWith(local::series)
                entries.map { DownloadItem(it, series[it.slug]) }.sortedWith(compareBy({ it.title.lowercase() }, { it.entry.episode.number }))
            }
            main.post { if (!closed && expected == generation) deliver(result.getOrNull(), result.isFailure) }
        }
    }
    fun refresh() {
        if (closed) return
        generation++; main.removeCallbacks(read); main.postDelayed(read, 120)
    }
    fun close() { closed = true; generation++; stop(); main.removeCallbacksAndMessages(null); jobs.shutdownNow() }
}
data class DownloadItem(val entry: Download, val series: Series?) {
    val key get() = "${entry.slug}:${entry.episode.number}"
    val title get() = series?.title ?: entry.episode.title
}

fun downloadSize(bytes: Long): String {
    val gigabytes = bytes >= 1024L * 1024 * 1024
    return String.format(java.util.Locale.forLanguageTag("pt-PT"), "%.1f %s",
        bytes.coerceAtLeast(0) / if (gigabytes) (1024.0 * 1024 * 1024) else (1024.0 * 1024), if (gigabytes) "GB" else "MB")
}
