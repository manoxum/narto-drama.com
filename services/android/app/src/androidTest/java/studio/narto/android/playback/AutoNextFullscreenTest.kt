package studio.narto.android.playback

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.screen.ScreenHostActivity
import java.io.File

@androidx.media3.common.util.UnstableApi
class AutoNextFullscreenTest {
    private fun video(root: View): PlayerView? {
        if (root is PlayerView) return root
        if (root is ViewGroup) for (i in 0 until root.childCount) video(root.getChildAt(i))?.let { return it }
        return null
    }
    @Test fun automaticNextKeepsTheFullscreenWindow() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val file = File(instrumentation.targetContext.cacheDir, "auto-next-test.mp4")
        instrumentation.context.assets.open("recovery.mp4").use { input -> file.outputStream().use { input.copyTo(it) } }
        val episodes = (1..2).map { Episode(it, "Episode $it", true, Uri.fromFile(file).toString(), "", false) }
        val detail = Detail(Series("auto-next-fixture", "Uma História"), episodes)
        val settings = PlaybackSettings(instrumentation.targetContext)
        val oldNext = settings.autoNext
        settings.autoNext = true
        var screen: PlayerScreen? = null
        var current = 1
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                lateinit var active: PlayerView
                lateinit var fullParent: ViewGroup
                scenario.onActivity { activity ->
                    val presentation = FullscreenSession(activity)
                    lateinit var render: (Int) -> Unit
                    render = { number ->
                        screen?.release(true)
                        current = number
                        screen = PlayerScreen(activity, detail, episodes[number - 1], 0.0, {}, {}, render, {},
                            dataSource = DefaultDataSource.Factory(activity), offline = false, presentation = presentation)
                        activity.setContentView(screen!!.root)
                        active = video(screen!!.root)!!
                        screen!!.resumeFullscreen()
                    }
                    render(1)
                }
                var ready = false
                repeat(80) { scenario.onActivity { ready = active.player!!.duration > 0 }; if (!ready) Thread.sleep(50) }
                scenario.onActivity {
                    assertTrue("Fixture did not become ready", ready)
                    active.findViewById<View>(androidx.media3.ui.R.id.exo_fullscreen).performClick()
                    fullParent = active.parent as ViewGroup
                    active.player!!.seekTo(active.player!!.duration - 100)
                }
                repeat(80) { scenario.onActivity { ready = current == 2 && active.player!!.currentPosition > 100 }; if (!ready) Thread.sleep(50) }
                scenario.onActivity {
                    assertEquals("Ended episode did not advance", 2, current)
                    assertSame("Automatic next left the fullscreen window", fullParent, active.parent)
                    assertTrue(fullParent.isAttachedToWindow)
                    assertTrue(active.player!!.playWhenReady)
                    screen?.release(); screen = null
                }
            }
        } finally { instrumentation.runOnMainSync { screen?.release() }; settings.autoNext = oldNext; file.delete() }
    }
}
