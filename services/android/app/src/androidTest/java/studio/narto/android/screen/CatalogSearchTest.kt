package studio.narto.android.screen

import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Series
import studio.narto.android.source.CatalogDiscovery
import studio.narto.android.storage.*
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

@androidx.media3.common.util.UnstableApi
class CatalogSearchTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun await(scenario: ActivityScenario<ScreenHostActivity>, title: String, titles: Set<String>) {
        val deadline = SystemClock.elapsedRealtime() + 6000
        while (SystemClock.elapsedRealtime() < deadline) {
            var first: String? = null
            scenario.onActivity { activity -> first = views(activity.findViewById(android.R.id.content))
                .filterIsInstance<TextView>().map { it.text.toString() }.firstOrNull { it in titles } }
            if (first == title) return
            Thread.sleep(50)
        }
        fail("The latest query did not become the first result")
    }
    @Test fun slowRemoteSearchDoesNotFreezeTypingOrOverwriteLatestResults() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val database = "search-test-${UUID.randomUUID()}.db"
        val local = LocalDatabase(context, database)
        val images = Images()
        var controller: CatalogSearch? = null
        val started = CountDownLatch(1)
        val interrupted = CountDownLatch(1)
        val source = object : CatalogDiscovery {
            override fun cancelSearch() = Unit
            override fun search(query: String): Boolean {
                if (query.startsWith("rejeitando")) {
                    started.countDown()
                    try { CountDownLatch(1).await() }
                    catch (_: InterruptedException) { interrupted.countDown() }
                }
                return false
            }
        }
        val target = Series("target", "Rejeitando as Cinco Destinadas")
        val next = Series("next", "O Marido Rejeitado é o Rei Oculto")
        val fixtures = (1..500).map { Series("fixture-$it", "Amor e drama $it",
            "Uma história de família, destino, vingança e esperança. ".repeat(12)) } + target + next
        try {
            local.save(fixtures)
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val search = CatalogSearch(local, HistoryStore(local, EpisodeStore(local)), source)
                    controller = search
                    lateinit var screen: CatalogScreen
                    screen = CatalogScreen(activity, images, "", "discover", {
                        search.query(screen, "discover", it, 24)
                    }, {}, {}, {}, {})
                    activity.setContentView(screen.root)
                    val input = views(screen.root).filterIsInstance<EditText>().single()
                    val start = SystemClock.elapsedRealtime()
                    input.setText("rejeitando as cindo destinadas")
                    assertTrue("Typing blocked the main thread", SystemClock.elapsedRealtime() - start < 250)
                }
                await(scenario, target.title, fixtures.map { it.title }.toSet())
                assertTrue(started.await(3, TimeUnit.SECONDS))
                scenario.onActivity { activity ->
                    val input = views(activity.findViewById(android.R.id.content)).filterIsInstance<EditText>().single()
                    val start = SystemClock.elapsedRealtime()
                    input.setText("o marido rejeitado e o rei oculto")
                    assertTrue("Typing waited for remote discovery", SystemClock.elapsedRealtime() - start < 250)
                }
                assertTrue(interrupted.await(2, TimeUnit.SECONDS))
                await(scenario, next.title, fixtures.map { it.title }.toSet())
            }
        } finally {
            controller?.close(); images.close(); local.close(); context.deleteDatabase(database)
        }
    }
}
