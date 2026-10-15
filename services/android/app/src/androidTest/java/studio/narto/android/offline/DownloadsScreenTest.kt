package studio.narto.android.offline

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Episode
import studio.narto.android.model.Series
import studio.narto.android.screen.ScreenHostActivity
import studio.narto.android.storage.LocalDatabase
import java.io.File
import java.util.UUID

@androidx.media3.common.util.UnstableApi
class DownloadsScreenTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun await(scenario: ActivityScenario<ScreenHostActivity>, condition: (List<View>) -> Boolean) {
        repeat(100) {
            var ready = false
            scenario.onActivity { ready = condition(views(it.findViewById(android.R.id.content))) }
            if (ready) return
            Thread.sleep(50)
        }
        fail("Downloads UI did not reach the expected state")
    }
    private fun removalDialog(): android.view.accessibility.AccessibilityNodeInfo {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        repeat(60) {
            instrumentation.waitForIdleSync()
            val root = instrumentation.uiAutomation.rootInActiveWindow
            if (root?.findAccessibilityNodeInfosByText("Remover este download?")?.any { it.className == "android.widget.TextView" && it.isVisibleToUser } == true) return root
            Thread.sleep(50)
        }
        error("Removal confirmation did not appear")
    }
    private fun capture(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync(); instrumentation.uiAutomation.waitForIdle(300, 3000)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(instrumentation.targetContext.cacheDir, "$name.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }; bitmap.recycle()
    }
    @Test fun libraryGroupsFiltersAndRefreshesWithoutLosingItsCards() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "downloads-ui-${UUID.randomUUID()}"
        val local = LocalDatabase(context, "$name.db")
        val store = OfflineStore(context, name)
        val episodes = (1..3).map { Episode(it, "Episode $it", true, "", "", false) }
        local.save(listOf(Series("story", "Meu Dom da Riqueza")))
        store.save("story", episodes[0], true, "ready", 16L * 1024 * 1024)
        store.save("story", episodes[1], false, "ready", 12L * 1024 * 1024)
        store.save("story", episodes[2], false, "downloading", 4L * 1024 * 1024)
        var opened = 0; var navigated = ""
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val config = android.content.res.Configuration(activity.resources.configuration).apply { fontScale = 1.3f }
                    val styled = android.view.ContextThemeWrapper(activity, studio.narto.android.R.style.NartoTheme).apply { applyOverrideConfiguration(config) }
                    activity.setContentView(DownloadsScreen(styled, local, {}, { opened = it.episode.number }, { navigated = it }, store,
                        { entry, done -> store.remove(entry.slug, entry.episode.number); done() }, {}).root)
                }
                await(scenario) { all -> all.any { it.contentDescription == "Assistir episódio 2 offline" } }
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    assertEquals(1, all.filterIsInstance<TextView>().count { it.text.toString() == "Meu Dom da Riqueza" })
                    assertTrue(all.filterIsInstance<TextView>().any { it.text.toString() == "2 disponíveis · 32,0 MB" })
                    assertFalse(all.single { it.contentDescription == "Assistir episódio 3 offline" }.isShown)
                    all.single { it.contentDescription == "Assistir episódio 2 offline" }.performClick()
                    assertEquals(2, opened)
                }
                capture("downloads-modern")
                lateinit var readyCard: View
                scenario.onActivity { activity ->
                    readyCard = views(activity.findViewById(android.R.id.content)).single { it.contentDescription == "Assistir episódio 1 offline" }
                }
                store.save("story", episodes[2], false, "ready", 10L * 1024 * 1024)
                await(scenario) { all -> all.single { it.contentDescription == "Assistir episódio 3 offline" }.isShown }
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    assertSame(readyCard, all.single { it.contentDescription == "Assistir episódio 1 offline" })
                    all.single { it.contentDescription == "Mostrar Guardados" }.performClick()
                }
                await(scenario) { all -> all.none { it.contentDescription == "Assistir episódio 2 offline" } }
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    assertTrue(all.filterIsInstance<TextView>().any { it.text.toString() == "1 disponível · 16,0 MB" })
                    all.single { it.contentDescription == "Mostrar Temporários" }.performClick()
                }
                await(scenario) { all -> all.none { it.contentDescription == "Assistir episódio 1 offline" } }
                scenario.onActivity { activity ->
                    views(activity.findViewById(android.R.id.content)).single { it.contentDescription == "Remover episódio 3" }.performClick()
                }
                removalDialog().findAccessibilityNodeInfosByText("Cancelar").single().performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK)
                assertNotNull("Cancel removed the file", store.find("story", 3))
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity { activity ->
                    views(activity.findViewById(android.R.id.content)).single { it.contentDescription == "Remover episódio 3" }.performClick()
                }
                val confirm = removalDialog().findAccessibilityNodeInfosByText("Remover").single {
                    it.className == "android.widget.Button" && it.text.toString().equals("Remover", ignoreCase = true)
                }
                assertTrue(confirm.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK))
                await(scenario) { all -> all.none { it.contentDescription == "Assistir episódio 3 offline" } }
                assertNull(store.find("story", 3)); assertNotNull(store.ready("story", 1))
                store.remove("story", 2)
                await(scenario) { all -> all.filterIsInstance<TextView>().any { it.text.toString() == "Sem temporários" } }
                scenario.onActivity { activity ->
                    views(activity.findViewById(android.R.id.content)).single { it.contentDescription == "Downloads offline" }.performClick()
                    assertEquals("downloads", navigated)
                }
            }
        } finally { local.close(); context.deleteDatabase("$name.db"); context.deleteSharedPreferences(name) }
    }
    @Test fun emptyLibraryExplainsHowToStartAndOffersDiscovery() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val name = "empty-downloads-${UUID.randomUUID()}"
        val local = LocalDatabase(context, "$name.db")
        val store = OfflineStore(context, name)
        var navigated = ""
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    activity.setContentView(DownloadsScreen(activity, local, {}, {}, { navigated = it }, store, { _, _ -> }, {}).root)
                }
                await(scenario) { all -> all.filterIsInstance<TextView>().any { it.text.toString() == "Ainda sem downloads" } }
                scenario.onActivity { activity ->
                    views(activity.findViewById(android.R.id.content)).single { it.contentDescription == "Explorar séries" }.performClick()
                    assertEquals("discover", navigated)
                }
                capture("downloads-empty-modern")
            }
        } finally { local.close(); context.deleteDatabase("$name.db"); context.deleteSharedPreferences(name) }
    }
}
