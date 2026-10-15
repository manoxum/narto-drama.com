package studio.narto.android.offline

import android.content.Context
import androidx.work.Worker
import androidx.work.WorkerParameters
import androidx.media3.common.MediaItem
import androidx.media3.common.StreamKey
import androidx.media3.exoplayer.offline.Downloader
import androidx.media3.exoplayer.offline.ProgressiveDownloader
import androidx.media3.exoplayer.hls.offline.HlsDownloader
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheWriter
import studio.narto.android.source.CatalogRepository
import studio.narto.android.storage.LocalDatabase
import studio.narto.android.storage.EpisodeStore
import studio.narto.android.source.SourceFailure
import java.util.concurrent.locks.ReentrantLock
import kotlin.concurrent.withLock

@androidx.media3.common.util.UnstableApi
class DownloadWorker(context: Context, parameters: WorkerParameters) : Worker(context, parameters) {
    @Volatile private var downloader: Downloader? = null
    override fun onStopped() { downloader?.cancel() }
    override fun doWork(): Result = lock.withLock {
        val slug = inputData.getString("slug") ?: return@withLock Result.failure()
        val number = inputData.getInt("number", 0)
        val store = OfflineStore(applicationContext)
        val entry = store.find(slug, number) ?: return@withLock Result.failure()
        if (isStopped) return@withLock Result.failure()
        fun automaticDisabled() = !store.find(slug, number).let { it?.pinned == true } &&
            !applicationContext.getSharedPreferences("download-settings", Context.MODE_PRIVATE).getBoolean("preload", true)
        if (automaticDisabled()) {
            store.save(slug, entry.episode, false, "paused", entry.bytes, existingOnly = true)
            return@withLock Result.success()
        }
        if (!entry.pinned && !DownloadPolicy.wifi(applicationContext)) return@withLock Result.retry()
        val cache = MediaStorage.cache(applicationContext)
        if (applicationContext.filesDir.usableSpace < DownloadPolicy.MAX_BYTES || cache.cacheSpace > DownloadPolicy.CACHE_BYTES) {
            store.save(slug, entry.episode, entry.pinned, "Sem espaço", existingOnly = true); return@withLock Result.failure()
        }
        var episode = entry.episode
        try {
            LocalDatabase(applicationContext).use { local ->
                CatalogRepository(applicationContext, local, EpisodeStore(local)).use { source ->
                    episode = source.playback(slug, number).episodes.first { it.number == number }
                }
            }
            if (episode.hls) episode = PublicHls.prepare(episode)
            val item = MediaItem.Builder().setUri(episode.media)
                .setStreamKeys(episode.cachedStreams.map { StreamKey(it.group, it.track) }).build()
            val factory = MediaStorage.factory(applicationContext, slug, number)
            downloader = if (episode.hls) HlsDownloader(item, factory) else ProgressiveDownloader(item, factory)
            store.save(slug, episode, entry.pinned, "downloading", existingOnly = true)
            var bytes = 0L; var last = 0L
            downloader!!.download { _, downloaded, _ ->
                val current = store.find(slug, number)
                if (downloaded > DownloadPolicy.MAX_BYTES || isStopped || current == null || automaticDisabled() || (!current.pinned && !DownloadPolicy.wifi(applicationContext))) {
                    downloader?.cancel(); throw SourceFailure("Download interrompido ou demasiado grande.")
                }
                bytes = downloaded
                if (System.currentTimeMillis() - last > 1000) { store.save(slug, episode, entry.pinned, "downloading", bytes, existingOnly = true); last = System.currentTimeMillis() }
            }
            if (episode.subtitle.isNotBlank()) {
                CacheWriter(factory.createDataSource(), DataSpec.Builder().setUri(episode.subtitle).build(), null) { _, cached, _ ->
                    if (cached > 2 * 1024 * 1024 || isStopped) throw SourceFailure("Legenda demasiado grande ou download cancelado.")
                }.cache()
            }
            if (isStopped || store.find(slug, number) == null) return@withLock Result.failure()
            store.save(slug, episode, entry.pinned, "ready", bytes, existingOnly = true)
            Result.success()
        } catch (_: Exception) {
            if (isStopped || store.find(slug, number) == null) return@withLock Result.failure()
            if (automaticDisabled()) {
                store.save(slug, episode, false, "paused", existingOnly = true); return@withLock Result.success()
            }
            store.save(slug, episode, entry.pinned, "failed", existingOnly = true)
            if (runAttemptCount < 2) Result.retry() else { MediaStorage.remove(applicationContext, slug, number); Result.failure() }
        } finally { downloader = null }
    }
    companion object { private val lock = ReentrantLock() }
}
