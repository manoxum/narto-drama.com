package studio.narto.android.offline

import android.net.Uri
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.StreamKey
import androidx.media3.datasource.*
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.hls.offline.HlsDownloader
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Episode
import studio.narto.android.model.CachedStream
import studio.narto.android.screen.ScreenHostActivity
import java.util.UUID

@androidx.media3.common.util.UnstableApi
class HlsOfflineTest {
    private class FixtureSource(private val files: Map<String, ByteArray>) : BaseDataSource(false) {
        private var bytes = byteArrayOf(); private var offset = 0; private var uri: Uri? = null
        override fun open(spec: DataSpec): Long {
            uri = spec.uri; bytes = files[spec.uri.path!!.substringAfter("/test/")] ?: error("Unselected rendition fetched")
            offset = spec.position.toInt(); return (bytes.size - offset).toLong()
        }
        override fun read(buffer: ByteArray, position: Int, length: Int): Int {
            if (offset >= bytes.size) return C.RESULT_END_OF_INPUT
            val count = minOf(length, bytes.size - offset); bytes.copyInto(buffer, position, offset, offset + count); offset += count; return count
        }
        override fun getUri() = uri
        override fun close() {}
    }
    @Test fun selectedVideoAndAudioAreCompleteWithoutAnyNetwork() {
        val instrumentation = InstrumentationRegistry.getInstrumentation(); val context = instrumentation.targetContext
        val files = mutableMapOf<String, ByteArray>()
        for ((folder, asset) in listOf("video" to "offline-hls", "audio" to "offline-audio")) {
            instrumentation.context.assets.list(asset)!!.forEach { name ->
                files["$folder/$name"] = instrumentation.context.assets.open("$asset/$name").use { it.readBytes() }
            }
        }
        files["master.m3u8"] = ("#EXTM3U\n#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio\",NAME=\"Primary\",DEFAULT=YES,URI=\"audio/index.m3u8\"\n" +
            "#EXT-X-MEDIA:TYPE=AUDIO,GROUP-ID=\"audio\",NAME=\"Unused\",DEFAULT=NO,URI=\"unselected.m3u8\"\n" +
            "#EXT-X-STREAM-INF:BANDWIDTH=1000000,AUDIO=\"audio\"\nvideo/index.m3u8\n").toByteArray()
        val slug = "hls-offline-" + UUID.randomUUID()
        val episode = Episode(1, "HLS Offline", true, "https://stream.narto-drama.com/test/master.m3u8", "", true,
            cachedStreams = listOf(CachedStream(0, 0), CachedStream(1, 0)))
        val item = MediaItem.Builder().setUri(episode.media).setStreamKeys(episode.cachedStreams.map { StreamKey(it.group, it.track) }).build()
        val factory = CacheDataSource.Factory().setCache(MediaStorage.cache(context))
            .setCacheKeyFactory { MediaStorage.prefix(slug, 1) + it.uri.toString() }.setUpstreamDataSourceFactory { FixtureSource(files) }
        HlsDownloader(item, factory).download(null)
        val store = OfflineStore(context); store.save(slug, episode, true, "ready")
        assertEquals(episode, OfflineStore(context).ready(slug, 1))
        var player: ExoPlayer? = null
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    player = ExoPlayer.Builder(activity).setMediaSourceFactory(DefaultMediaSourceFactory(
                        MediaStorage.factory(context, slug, 1, network = false))).build().apply { setMediaItem(item); prepare(); play() }
                    val active = player!!; activity.setContentView(PlayerView(activity).apply { this.player = active })
                }
                var ready = false
                repeat(100) {
                    scenario.onActivity { ready = player!!.currentPosition > 1000 && player!!.audioFormat != null && player!!.videoFormat != null }
                    if (!ready) Thread.sleep(100)
                }
                scenario.onActivity {
                    assertNull("Cached audio/video attempted an unavailable network request", player!!.playerError)
                    assertTrue("Offline HLS did not render audio and video", ready)
                    player?.release(); player = null
                }
            }
        } finally {
            instrumentation.runOnMainSync { player?.release() }; store.remove(slug, 1); MediaStorage.remove(context, slug, 1)
        }
    }
}
