package studio.narto.android.detail

import android.os.SystemClock
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.offline.OfflineStore
import studio.narto.android.screen.*
import java.util.UUID

@androidx.media3.common.util.UnstableApi
class DetailRefreshTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()

    private fun drag(view: View, dy: Int, cancel: Boolean = false) {
        val start = SystemClock.uptimeMillis()
        val x = view.width / 2f
        val y = Theme.dp(view.context, 30).toFloat()
        fun send(action: Int, offset: Int, delay: Long) {
            MotionEvent.obtain(start, start + delay, action, x, y + Theme.dp(view.context, offset), 0).also {
                view.dispatchTouchEvent(it); it.recycle()
            }
        }
        send(MotionEvent.ACTION_DOWN, 0, 0)
        for (step in 1..10) send(MotionEvent.ACTION_MOVE, dy * step / 10, step * 30L)
        send(if (cancel) MotionEvent.ACTION_CANCEL else MotionEvent.ACTION_UP, dy, 320)
    }

    @Test fun pullingAtTopRefreshesOnceAndScrollingShortOrCancelledGesturesDoNot() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "detail-refresh-${UUID.randomUUID()}"
        val preferences = context.getSharedPreferences(name, 0)
        val images = Images { _, _ -> }
        val detail = Detail(Series("refresh-fixture", "Série", "Sinopse ".repeat(50)),
            (1..30).map { Episode(it, "Episódio $it", false, "", "", false) })
        var requests = 0
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                lateinit var reload: SwipeRefreshLayout
                lateinit var scroll: ScrollView
                lateinit var button: View
                scenario.onActivity { activity ->
                    val screen = DetailScreen(activity, detail, false, null, images, {}, {}, {},
                        store = OfflineStore(context, name), preferences = preferences, refresh = { requests++ })
                    activity.setContentView(screen.root)
                    reload = views(screen.root).filterIsInstance<SwipeRefreshLayout>().single()
                    scroll = views(screen.root).filterIsInstance<ScrollView>().single()
                    button = views(screen.root).single { it.contentDescription == "Atualizar série" }
                }
                instrumentation.waitForIdleSync()
                fun settle() { instrumentation.uiAutomation.waitForIdle(400, 3000); instrumentation.waitForIdleSync() }
                scenario.onActivity {
                    assertTrue(reload.height > Theme.dp(context, 260))
                    scroll.scrollTo(0, Theme.dp(context, 700))
                    assertTrue(reload.canChildScrollUp())
                    drag(reload, 180)
                }
                settle()
                scenario.onActivity {
                    assertEquals(0, requests); assertFalse(reload.isRefreshing)
                    scroll.scrollTo(0, 0)
                    assertFalse(reload.canChildScrollUp())
                    drag(reload, 20)
                }
                settle()
                scenario.onActivity { assertEquals(0, requests); drag(reload, 220, cancel = true) }
                settle()
                scenario.onActivity { assertEquals(0, requests); drag(reload, 220) }
                settle()
                scenario.onActivity {
                    assertEquals(1, requests); assertTrue(reload.isRefreshing)
                    drag(reload, 220); button.performClick()
                }
                settle()
                scenario.onActivity {
                    assertEquals("An active refresh must not be duplicated", 1, requests)
                    reload.isRefreshing = false
                }
                settle()
                scenario.onActivity { button.performClick(); assertEquals(2, requests); assertTrue(reload.isRefreshing) }
            }
        } finally { images.close(); context.deleteSharedPreferences(name) }
    }
}
