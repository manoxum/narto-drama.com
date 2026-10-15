package studio.narto.android.offline

import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Episode
import java.util.UUID

@androidx.media3.common.util.UnstableApi
class OfflineRetentionTest {
    @Test fun cleanupDeletesOnlyWatchedExpiredTemporaryFilesAndDoesNotExtendTheirDeadline() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val slug = "retention-${UUID.randomUUID()}"
        val store = OfflineStore(context)
        val cache = MediaStorage.cache(context)
        val watched = System.currentTimeMillis()
        val episodes = (1..4).map { Episode(it, "Episode $it", true, "https://stream-e1.narto-drama.com/fixture.mp4", "", false) }
        try {
            episodes.forEach { episode ->
                val key = MediaStorage.prefix(slug, episode.number) + "fixture"
                val factory = CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory { ByteArrayDataSource(ByteArray(16)) }
                CacheWriter(factory.createDataSource(), DataSpec.Builder().setUri("memory:fixture").setKey(key).setLength(16).build(), null, null).cache()
                store.save(slug, episode, episode.number == 2, "ready", 16)
            }
            assertTrue(store.watched(slug, 1, watched))
            assertFalse(store.watched(slug, 1, watched + 1000))
            store.save(slug, episodes[0], false, "ready", 16)
            assertEquals(watched, store.find(slug, 1)!!.watchedAt)
            store.watched(slug, 3, watched + 1000)
            assertEquals(0, Downloads.cleanup(context, watched + DownloadPolicy.WATCHED_RETENTION_MS - 1, slug).get())
            assertNotNull(store.ready(slug, 1))
            assertEquals(1, Downloads.cleanup(context, watched + DownloadPolicy.WATCHED_RETENTION_MS, slug).get())
            assertNull(store.find(slug, 1))
            assertFalse(cache.keys.any { it.startsWith(MediaStorage.prefix(slug, 1)) })
            assertNotNull(store.ready(slug, 2)); assertNotNull(store.ready(slug, 3)); assertNotNull(store.ready(slug, 4))
            store.save(slug, episodes[2], true, "ready", 16)
            assertEquals(0, Downloads.cleanup(context, watched + DownloadPolicy.WATCHED_RETENTION_MS + 2000, slug).get())
            assertNotNull(store.ready(slug, 3))
            val current = System.currentTimeMillis()
            store.watched(slug, 4, current - DownloadPolicy.WATCHED_RETENTION_MS - 1)
            assertNull("Expired files were still offered for offline playback", store.ready(slug, 4))
            assertEquals(1, Downloads.cleanup(context, current, slug).get())
            assertFalse(cache.keys.any { it.startsWith(MediaStorage.prefix(slug, 4)) })
        } finally { episodes.forEach { store.remove(slug, it.number); MediaStorage.remove(context, slug, it.number) } }
    }
}
