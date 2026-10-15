package studio.narto.android.playback

import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.analytics.AnalyticsListener
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.screen.ScreenHostActivity
import java.io.File

@androidx.media3.common.util.UnstableApi
class DecoderPolicyTest {
    @Test fun fallbackDecodesFramesWithSoftwareOnDevice() {
        val context = InstrumentationRegistry.getInstrumentation().context
        val clip = File(InstrumentationRegistry.getInstrumentation().targetContext.cacheDir, "decoder-test.mp4")
        context.assets.open("recovery.mp4").use { input -> clip.outputStream().use { input.copyTo(it) } }
        var player: ExoPlayer? = null
        var decoder = ""
        var rendered = false
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    player = ExoPlayer.Builder(activity, DecoderPolicy.renderers(activity, true)).build().apply {
                        addAnalyticsListener(object : AnalyticsListener {
                            override fun onVideoDecoderInitialized(eventTime: AnalyticsListener.EventTime,
                                decoderName: String, initializedTimestampMs: Long, initializationDurationMs: Long) {
                                decoder = decoderName
                            }
                            override fun onRenderedFirstFrame(eventTime: AnalyticsListener.EventTime, output: Any, renderTimeMs: Long) {
                                rendered = true
                            }
                        })
                        setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(clip))); prepare(); play()
                    }
                    val activePlayer = player!!
                    activity.setContentView(PlayerView(activity).apply { this.player = activePlayer })
                }
                repeat(100) {
                    var ready = false
                    scenario.onActivity { ready = rendered }
                    if (!ready) Thread.sleep(100)
                }
                scenario.onActivity {
                    assertTrue("Software fallback did not render a video frame", rendered)
                    assertTrue("Expected a software decoder, got $decoder", decoder.startsWith("c2.android.") || decoder.startsWith("OMX.google."))
                    player?.release(); player = null
                }
            }
        } finally {
            InstrumentationRegistry.getInstrumentation().runOnMainSync { player?.release(); player = null }
            clip.delete()
        }
    }
}
