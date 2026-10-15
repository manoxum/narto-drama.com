package studio.narto.android.offline

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.datasource.*
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Episode
import studio.narto.android.screen.ScreenHostActivity
import java.util.UUID

@androidx.media3.common.util.UnstableApi
class OfflinePlaybackTest {
    private class Clip(private val bytes: ByteArray) : BaseDataSource(false) {
        var offset = 0
        override fun open(spec: DataSpec): Long { offset = spec.position.toInt(); return (bytes.size - offset).toLong() }
        override fun read(buffer: ByteArray, position: Int, length: Int): Int {
            if (offset >= bytes.size) return C.RESULT_END_OF_INPUT
            val count = minOf(length, bytes.size - offset); bytes.copyInto(buffer, position, offset, offset + count); offset += count; return count
        }
        override fun getUri() = Uri.parse("https://stream.narto-drama.com/public/offline-test.mp4")
        override fun close() {}
    }
    @Test fun legacyDatesRemainUnknownUntilANewDownloadCompletes() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val slug = "download-date-test-${UUID.randomUUID()}"
        val store = OfflineStore(context)
        val episode = Episode(1, "One", true, "https://stream.narto-drama.com/public/date-fixture.mp4", "", false)
        val preferences = context.getSharedPreferences("offline-downloads", android.content.Context.MODE_PRIVATE)
        try {
            store.save(slug, episode, false, "ready", 16)
            val raw = org.json.JSONObject(preferences.getString(store.key(slug, 1), null)!!)
            raw.remove("completed_at")
            preferences.edit().putString(store.key(slug, 1), raw.toString()).commit()
            assertEquals(0L, store.find(slug, 1)!!.completedAt)
            store.save(slug, episode, true, "ready", 16)
            assertEquals("Promotion invented a download date", 0L, store.find(slug, 1)!!.completedAt)
            raw.put("completed_at", 1000).put("pinned", true)
            preferences.edit().putString(store.key(slug, 1), raw.toString()).commit()
            store.save(slug, episode, true, "queued")
            assertEquals(0L, store.find(slug, 1)!!.completedAt)
            store.save(slug, episode, true, "downloading", 8)
            assertEquals(0L, store.find(slug, 1)!!.completedAt)
            store.save(slug, episode, true, "ready", 16)
            assertTrue("New download reused the old completion date", store.find(slug, 1)!!.completedAt > 1000)
        } finally { store.remove(slug, 1) }
    }
    @Test fun downloadedVideoPlaysWithNoNetworkSourceAndSurvivesReopen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val slug = "offline-test-" + UUID.randomUUID()
        val episode = Episode(1, "Offline", true, "https://stream.narto-drama.com/public/offline-test.mp4", "", false)
        val bytes = instrumentation.context.assets.open("recovery.mp4").use { it.readBytes() }
        val factory = CacheDataSource.Factory().setCache(MediaStorage.cache(context))
            .setCacheKeyFactory { MediaStorage.prefix(slug, 1) + it.uri.toString() }
            .setUpstreamDataSourceFactory { Clip(bytes) }
        CacheWriter(factory.createDataSource(), DataSpec.Builder().setUri(episode.media).build(), null, null).cache()
        val store = OfflineStore(context)
        store.save(slug, episode, true, "ready", bytes.size.toLong())
        assertEquals(episode, OfflineStore(context).ready(slug, 1))
        val completedAt = store.find(slug, 1)!!.completedAt
        assertTrue(completedAt > 0)
        store.save(slug, episode, false, "ready", bytes.size.toLong())
        assertTrue(OfflineStore(context).find(slug, 1)!!.pinned)
        assertEquals("Download date changed after updating metadata", completedAt, store.find(slug, 1)!!.completedAt)
        var player: ExoPlayer? = null
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    player = ExoPlayer.Builder(activity).setMediaSourceFactory(DefaultMediaSourceFactory(
                        MediaStorage.factory(context, slug, 1, network = false))).build().apply {
                        setMediaItem(MediaItem.fromUri(episode.media)); prepare(); play()
                    }
                    val active = player!!; activity.setContentView(PlayerView(activity).apply { this.player = active })
                }
                var advanced = false
                repeat(100) { scenario.onActivity { advanced = player!!.currentPosition > 1000 }; if (!advanced) Thread.sleep(100) }
                scenario.onActivity { assertNull("Offline playback requested unavailable network data", player!!.playerError); assertTrue(advanced); player?.release(); player = null }
            }
        } finally {
            instrumentation.runOnMainSync { player?.release() }
            store.remove(slug, 1); MediaStorage.remove(context, slug, 1)
        }
        store.save(slug, episode, true, "ready", existingOnly = true)
        assertNull("Cancelled worker resurrected a removed download", store.find(slug, 1))
    }
}
