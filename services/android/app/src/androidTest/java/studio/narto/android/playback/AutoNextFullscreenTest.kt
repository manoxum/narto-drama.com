package studio.narto.android.playback

import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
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
    private fun caption(root: View, text: String): TextView? {
        if (root is TextView && root.text.toString() == text) return root
        if (root is ViewGroup) for (i in 0 until root.childCount) caption(root.getChildAt(i), text)?.let { return it }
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
                        if (number == 2) active.player!!.setPlaybackSpeed(.1f)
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
                    assertTrue("Fullscreen omitted the current episode counter", caption(active, "EPISÓDIO 1 / 2")?.isShown == true)
                    active.player!!.seekTo(active.player!!.duration - 100)
                }
                repeat(80) { scenario.onActivity { ready = current == 2 && active.player!!.currentPosition > 100 }; if (!ready) Thread.sleep(50) }
                scenario.onActivity {
                    assertEquals("Ended episode did not advance", 2, current)
                    assertSame("Automatic next left the fullscreen window", fullParent, active.parent)
                    assertTrue(fullParent.isAttachedToWindow)
                    assertTrue(active.player!!.playWhenReady)
                }
                Thread.sleep(5300)
                scenario.onActivity {
                    assertEquals("Fixture ended before the controller check", 2, current)
                    assertTrue("Next episode stopped playing", active.player!!.isPlaying)
                    assertFalse("Controls stayed visible after automatic next", active.isControllerFullyVisible)
                    assertFalse("Episode counter stayed visible without controls", caption(active, "EPISÓDIO 2 / 2")!!.isShown)
                    active.performClick()
                }
                Thread.sleep(350)
                scenario.onActivity {
                    assertTrue("Touch did not reveal controls", active.isControllerFullyVisible)
                    assertTrue("Fullscreen counter did not advance", caption(active, "EPISÓDIO 2 / 2")!!.isShown)
                    active.player!!.pause()
                }
                val bitmap = instrumentation.uiAutomation.takeScreenshot()
                File(instrumentation.targetContext.cacheDir, "fullscreen-counter.png").outputStream().use {
                    bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it)
                }
                bitmap.recycle()
                Thread.sleep(3300)
                scenario.onActivity {
                    assertTrue("Paused controls must remain available", active.isControllerFullyVisible)
                    active.player!!.play()
                }
                Thread.sleep(5300)
                scenario.onActivity {
                    assertFalse("Controls did not hide after resuming", active.isControllerFullyVisible)
                    assertFalse(caption(active, "EPISÓDIO 2 / 2")!!.isShown)
                    active.showController()
                    active.findViewById<View>(androidx.media3.ui.R.id.exo_fullscreen).performClick()
                }
                Thread.sleep(350)
                scenario.onActivity {
                    assertTrue("Fullscreen exit did not restore the player", active.parent !== fullParent)
                    assertFalse("Fullscreen counter leaked into the embedded player", caption(active, "EPISÓDIO 2 / 2")!!.isShown)
                    screen?.release(); screen = null
                }
            }
        } finally { instrumentation.runOnMainSync { screen?.release() }; settings.autoNext = oldNext; file.delete() }
    }
}
