package studio.narto.android.offline

import android.content.Context
import androidx.work.*
import studio.narto.android.model.Detail
import java.util.concurrent.TimeUnit
import java.util.concurrent.Executors
import android.os.Handler
import android.os.Looper

@androidx.media3.common.util.UnstableApi
object Downloads {
    private val io = Executors.newSingleThreadExecutor()
    fun enqueue(context: Context, detail: Detail, number: Int, pinned: Boolean) { io.execute { request(context.applicationContext, detail, number, pinned) } }
    private fun request(context: Context, detail: Detail, number: Int, pinned: Boolean) {
        val episode = detail.episodes.firstOrNull { it.number == number && it.playable } ?: return
        val store = OfflineStore(context)
        val old = store.find(detail.series.slug, number)
        if (old?.state == "ready") { if (pinned) store.save(old.slug, old.episode, true, "ready", old.bytes); return }
        store.save(detail.series.slug, episode, pinned, "queued")
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf("slug" to detail.series.slug, "number" to number))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(if (pinned) NetworkType.CONNECTED else NetworkType.UNMETERED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .addTag("offline-media").build()
        WorkManager.getInstance(context).enqueueUniqueWork("download:${store.key(detail.series.slug, number)}",
            if (pinned) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP, request)
    }
    fun preload(context: Context, detail: Detail, number: Int) {
        if (!DownloadPolicy.wifi(context)) return
        io.execute {
        val wanted = listOf(number) + DownloadPolicy.next(detail.episodes, number).map { it.number }
        wanted.forEach { request(context.applicationContext, detail, it, false) }
        }
    }
    fun remove(context: Context, entry: Download, done: () -> Unit = {}) {
        io.execute { erase(context.applicationContext, entry); Handler(Looper.getMainLooper()).post(done) }
    }
    fun pausePreload(context: Context) {
        io.execute {
            if (context.getSharedPreferences("download-settings", Context.MODE_PRIVATE).getBoolean("preload", true)) return@execute
            val store = OfflineStore(context)
            store.entries().filter { !it.pinned && it.state in listOf("queued", "downloading") }.forEach { entry ->
                WorkManager.getInstance(context).cancelUniqueWork("download:${store.key(entry.slug, entry.episode.number)}")
                store.save(entry.slug, entry.episode, false, "paused", entry.bytes, existingOnly = true)
            }
        }
    }
    fun cleanup(context: Context, now: Long = System.currentTimeMillis(), slug: String? = null) = io.submit<Int> {
        val expired = OfflineStore(context).entries().filter {
            (slug == null || it.slug == slug) && DownloadPolicy.expired(it.pinned, it.watchedAt, now) && !MediaStorage.isActive(it.slug, it.episode.number)
        }
        expired.forEach { erase(context.applicationContext, it) }
        expired.size
    }
    private fun erase(context: Context, entry: Download) {
        OfflineStore(context).remove(entry.slug, entry.episode.number)
        WorkManager.getInstance(context).cancelUniqueWork("download:${OfflineStore(context).key(entry.slug, entry.episode.number)}")
        MediaStorage.remove(context, entry.slug, entry.episode.number)
    }
}
