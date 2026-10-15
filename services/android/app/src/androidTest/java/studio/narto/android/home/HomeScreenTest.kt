package studio.narto.android.home

import android.view.View
import android.view.ViewGroup
import android.widget.*
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.browse.CatalogFilters
import studio.narto.android.offline.OfflineStore
import studio.narto.android.screen.*
import studio.narto.android.source.CatalogDiscovery
import studio.narto.android.storage.*
import java.io.File
import java.util.UUID
import java.util.concurrent.atomic.AtomicInteger

@androidx.media3.common.util.UnstableApi
class HomeScreenTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup) (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun await(scenario: ActivityScenario<ScreenHostActivity>, ready: (List<View>) -> Boolean) {
        repeat(100) {
            var done = false; scenario.onActivity { done = ready(views(it.findViewById(android.R.id.content))) }
            if (done) return
            Thread.sleep(50)
        }
        fail("Home did not reach the expected state")
    }
    @Test fun realLocalSnapshotBuildsScrollableShelvesAndPreservesSearchAndOfflineActions() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "home-ui-${UUID.randomUUID()}"
        val local = LocalDatabase(context, "$name.db")
        val episodes = EpisodeStore(local); val history = HistoryStore(local, episodes); val store = OfflineStore(context, name)
        val rendered = AtomicInteger()
        val images = Images { url, image ->
            rendered.incrementAndGet()
            val color = android.graphics.Color.rgb(70 + url.hashCode().and(63), 38, 55)
            image.setImageDrawable(android.graphics.drawable.GradientDrawable(android.graphics.drawable.GradientDrawable.Orientation.TL_BR, intArrayOf(color, Theme.panel)))
        }
        var search: CatalogSearch? = null; var opened: HomeItem? = null
        val catalog = (1..10).map { Series("story-$it", if (it == 1) "Meu Dom da Riqueza" else "História $it", poster = "fixture:$it", tags = listOf("Romance"), audio = if (it % 2 == 0) "dubbed" else "", episodeCount = 4) }
        try {
            local.save(catalog)
            catalog.take(2).forEach { series -> episodes.save(Detail(series, (1..4).map { Episode(it, "Episode $it", true, "", "", false) })) }
            history.record(Progress("story-1", 3, 20.0, 100.0, false, 1))
            history.follow(Follow("story-4", true, 2))
            store.save("story-2", Episode(2, "Episode 2", true, "", "", false), true, "ready", 1024)
            store.save("story-3", Episode(1, "Episode 1", true, "", "", false), false, "downloading", 512)
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val config = android.content.res.Configuration(activity.resources.configuration).apply { fontScale = 1.3f }
                    val styled = android.view.ContextThemeWrapper(activity, studio.narto.android.R.style.NartoTheme).apply { applyOverrideConfiguration(config) }
                    val controller = CatalogSearch(local, history, object : CatalogDiscovery { override fun search(query: String) = false; override fun cancelSearch() = Unit }, store)
                    controller.filters = CatalogFilters(genres = setOf("Romance"))
                    search = controller
                    lateinit var screen: CatalogScreen
                    screen = CatalogScreen(styled, images, "", "discover", { controller.query(screen, "discover", it, 24) }, {}, {}, {}, {}, openHome = { opened = it })
                    val p = Theme.dp(activity, 18); screen.root.setPadding(p, p, p, p)
                    activity.setContentView(screen.root); controller.refresh(screen, "discover", "", 24)
                }
                await(scenario) { all -> all.any { it.tag == "home:Guardados offline" } }
                await(scenario) { rendered.get() > 0 }
                instrumentation.waitForIdleSync()
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    val resume = all.single { it.tag == "home:Continuar a assistir" }
                    views(resume).single { it.contentDescription?.toString()?.startsWith("Continuar Meu Dom") == true }.performClick()
                    assertEquals(3, opened?.episode)
                    assertEquals(setOf("Romance"), search?.filters?.genres)
                    val offline = all.single { it.tag == "home:Guardados offline" }
                    views(offline).single { it.contentDescription?.toString()?.startsWith("Assistir offline História 2") == true }.performClick()
                    assertEquals(2, opened?.offline?.episode?.number)
                    assertTrue(all.none { it.tag == "home:Prontos para ver" })
                    assertTrue("Hidden covers were eagerly loaded", rendered.get() < 10)
                }
                val bitmap = instrumentation.uiAutomation.takeScreenshot()
                File(context.cacheDir, "home-carousels.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }; bitmap.recycle()
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    val shelf = all.single { it.tag == "home:Adicionados recentemente" }
                    val vertical = all.filterIsInstance<ScrollView>().single()
                    vertical.scrollTo(0, shelf.top)
                }
                instrumentation.waitForIdleSync()
                scenario.onActivity { activity ->
                    val shelf = views(activity.findViewById(android.R.id.content)).single { it.tag == "home:Adicionados recentemente" }
                    val all = views(shelf)
                    assertFalse(all.single { it.contentDescription == "Anterior: Adicionados recentemente" }.isEnabled)
                    all.single { it.contentDescription == "Seguinte: Adicionados recentemente" }.performClick()
                }
                await(scenario) { all -> views(all.single { it.tag == "home:Adicionados recentemente" }).filterIsInstance<HorizontalScrollView>().single().scrollX > 0 }
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    all.single { it.contentDescription == "Abrir pesquisa" }.performClick()
                    assertTrue(all.filterIsInstance<EditText>().single().isShown)
                    all.filterIsInstance<EditText>().single().setText("riqueza")
                }
                await(scenario) { all -> all.filterIsInstance<TextView>().any { it.text.toString() == "Resultados" } && all.none { it.tag?.toString()?.startsWith("home:") == true } }
            }
        } finally { search?.close(); images.close(); local.close(); context.deleteDatabase("$name.db"); context.deleteSharedPreferences(name) }
    }
}
