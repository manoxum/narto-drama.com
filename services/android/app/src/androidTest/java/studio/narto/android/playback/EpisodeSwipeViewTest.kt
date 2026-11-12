package studio.narto.android.playback

import android.net.Uri
import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import androidx.media3.datasource.DefaultDataSource
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.screen.ScreenHostActivity
import java.io.File

@androidx.media3.common.util.UnstableApi
class EpisodeSwipeViewTest {
    private fun video(root: View): SwipePlayerView? {
        if (root is SwipePlayerView) return root
        if (root is ViewGroup) for (i in 0 until root.childCount) video(root.getChildAt(i))?.let { return it }
        return null
    }
    private fun drag(view: SwipePlayerView, dx: Float, dy: Float, cancel: Boolean = false, startY: Float? = null) {
        val x = view.width / 2f
        val y = startY ?: if (dy < 0) view.height * .7f else view.height * .2f
        val start = SystemClock.uptimeMillis()
        fun send(action: Int, px: Float, py: Float, delay: Long) {
            MotionEvent.obtain(start, start + delay, action, px, py, 0).also { view.dispatchTouchEvent(it); it.recycle() }
        }
        send(MotionEvent.ACTION_DOWN, x, y, 0)
        send(MotionEvent.ACTION_MOVE, x + dx, y + dy, 80)
        send(if (cancel) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP, x + dx, y + dy, 100)
    }
    @Test fun swipesNavigateWithinBoundsAndKeepFullscreenWhileControlsStillWork() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val file = File(instrumentation.targetContext.cacheDir, "swipe-test.mp4")
        instrumentation.context.assets.open("recovery.mp4").use { input -> file.outputStream().use { input.copyTo(it) } }
        val episodes = (1..2).map { Episode(it, "Episode $it", true, Uri.fromFile(file).toString(), "", false) }
        val detail = Detail(Series("swipe-fixture", "Uma História"), episodes)
        var screen: PlayerScreen? = null
        var current = 1
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                lateinit var active: SwipePlayerView
                lateinit var fullParent: ViewGroup
                var distance = 0f
                scenario.onActivity { activity ->
                    val presentation = FullscreenSession(activity)
                    lateinit var render: (Int) -> Unit
                    render = { number ->
                        screen?.release(true); current = number
                        screen = PlayerScreen(activity, detail, episodes[number - 1], 0.0, {}, {}, render, {},
                            autoplay = false, dataSource = DefaultDataSource.Factory(activity), offline = false, presentation = presentation)
                        activity.setContentView(screen!!.root)
                        active = video(screen!!.root)!!
                        screen!!.resumeFullscreen()
                        active.hideController()
                    }
                    distance = activity.resources.displayMetrics.density * 80
                    render(1)
                }
                fun swipe(dx: Float, dy: Float, expected: Int, cancel: Boolean = false) {
                    instrumentation.waitForIdleSync()
                    scenario.onActivity {
                        assertTrue(active.height > distance)
                        active.hideController()
                        drag(active, dx, dy, cancel)
                        assertEquals(expected, current)
                    }
                }
                swipe(0f, distance, 1)
                swipe(distance, -10f, 1)
                swipe(0f, -10f, 1)
                swipe(0f, -distance, 1, cancel = true)
                swipe(0f, -distance, 2)
                swipe(0f, -distance, 2)
                swipe(0f, distance, 1)
                instrumentation.waitForIdleSync()
                scenario.onActivity { active.showController() }
                instrumentation.waitForIdleSync()
                scenario.onActivity {
                    val bar = active.findViewById<View>(androidx.media3.ui.R.id.exo_progress)
                    val barLocation = IntArray(2); val videoLocation = IntArray(2)
                    bar.getLocationOnScreen(barLocation); active.getLocationOnScreen(videoLocation)
                    assertTrue(bar.isShown)
                    drag(active, 0f, -distance, startY = barLocation[1] - videoLocation[1] + bar.height / 2f)
                    assertEquals("Seeking must not change the episode", 1, current)
                    active.findViewById<View>(androidx.media3.ui.R.id.exo_fullscreen).performClick()
                    fullParent = active.parent as ViewGroup
                }
                swipe(0f, -distance, 2)
                scenario.onActivity { assertSame(fullParent, active.parent) }
                swipe(0f, distance, 1)
                scenario.onActivity {
                    assertSame(fullParent, active.parent)
                    active.findViewById<View>(androidx.media3.ui.R.id.exo_fullscreen).performClick()
                    assertNotSame(fullParent, active.parent)
                    screen?.release(); screen = null
                }
            }
        } finally { instrumentation.runOnMainSync { screen?.release() }; file.delete() }
    }
}
