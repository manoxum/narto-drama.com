package studio.narto.android.playback

import android.widget.FrameLayout
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.screen.ScreenHostActivity
import java.io.File

@androidx.media3.common.util.UnstableApi
class FullscreenTest {
    @Test fun exitingDuringEpisodePreparationPreventsReentry() {
        ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val session = FullscreenSession(activity)
                val first = PlayerView(activity)
                val root = FrameLayout(activity).apply { addView(first) }
                activity.setContentView(root)
                val fullscreen = Fullscreen(activity, first, session)
                first.findViewById<android.view.View>(androidx.media3.ui.R.id.exo_fullscreen).performClick()
                assertTrue(session.active)
                fullscreen.release(true)
                assertTrue("Preparation closed the immersive window", session.active)
                session.exit()
                val next = PlayerView(activity)
                root.removeAllViews(); root.addView(next)
                Fullscreen(activity, next, session).resume()
                assertFalse(session.active)
                assertSame("User exit was ignored after preparing the next episode", root, next.parent)
            }
        }
    }
    @Test fun enterAndExitKeepTheSamePlayerAndPosition() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val file = File(instrumentation.targetContext.cacheDir, "fullscreen-test.mp4")
        instrumentation.context.assets.open("recovery.mp4").use { input -> file.outputStream().use { input.copyTo(it) } }
        var player: ExoPlayer? = null
        var fullscreen: Fullscreen? = null
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                lateinit var view: PlayerView
                lateinit var root: FrameLayout
                scenario.onActivity { activity ->
                    player = ExoPlayer.Builder(activity).build().apply { setMediaItem(MediaItem.fromUri(android.net.Uri.fromFile(file))); prepare(); play() }
                    val active = player!!
                    view = PlayerView(activity).apply { this.player = active }
                    root = FrameLayout(activity).apply { addView(view, FrameLayout.LayoutParams(-1, -1)) }
                    activity.setContentView(root); fullscreen = Fullscreen(activity, view)
                }
                var ready = false
                repeat(100) { scenario.onActivity { ready = player!!.currentPosition > 500 }; if (!ready) Thread.sleep(100) }
                var position = 0L
                scenario.onActivity {
                    assertTrue(ready)
                    position = player!!.currentPosition
                    view.findViewById<android.view.View>(androidx.media3.ui.R.id.exo_fullscreen).performClick()
                    assertNotSame("Video did not move to the fullscreen window", root, view.parent)
                    assertSame(player, view.player)
                }
                // A real exit tap occurs after the new window attaches and
                // Media3 reconnects its controller to the existing player.
                var attached = false
                repeat(40) { scenario.onActivity { attached = view.isAttachedToWindow && view.width > 0 }; if (!attached) Thread.sleep(50) }
                scenario.onActivity {
                    assertTrue("Fullscreen window did not attach", attached)
                    view.findViewById<android.view.View>(androidx.media3.ui.R.id.exo_fullscreen).performClick()
                }
                var restored = false
                repeat(20) { scenario.onActivity { restored = view.parent === root }; if (!restored) Thread.sleep(50) }
                scenario.onActivity {
                    assertTrue("Fullscreen exit did not restore the embedded video", restored)
                    assertSame(root, view.parent); assertSame(player, view.player)
                    assertTrue(player!!.currentPosition >= position); assertTrue(player!!.playWhenReady)
                    player?.release(); player = null
                }
            }
        } finally {
            instrumentation.runOnMainSync { fullscreen?.exit(); player?.release() }
            file.delete()
        }
    }
}
