package studio.narto.android.screen

import android.graphics.Bitmap
import android.graphics.Rect
import android.content.res.Configuration
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import studio.narto.android.model.*
import studio.narto.android.playback.PlaybackControls
import java.io.File

@androidx.media3.common.util.UnstableApi
@RunWith(AndroidJUnit4::class)
class ControlsTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun capture(name: String) {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        instrumentation.waitForIdleSync()
        instrumentation.uiAutomation.waitForIdle(300, 4000)
        val bitmap = instrumentation.uiAutomation.takeScreenshot()
        File(instrumentation.targetContext.cacheDir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
    }
    @Test fun navigationUsesOnlyIconsWithAnUnderlineAndAccessibleDestinations() {
        ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val destinations = mutableListOf<String>()
                val bar = NavigationBar(activity, "list", destinations::add).root
                activity.setContentView(bar)
                val children = views(bar)
                assertTrue(bar.background is android.graphics.drawable.ColorDrawable)
                assertTrue(children.none { it is android.widget.TextView })
                val underlines = children.filter { it.tag == "tab-underline" }
                assertEquals(4, underlines.size)
                assertEquals(listOf(false, true, false, false), underlines.map { it.visibility == View.VISIBLE })
                val icons = (0 until bar.childCount).map { bar.getChildAt(it) }
                assertEquals(listOf("Descobrir", "Minha lista", "Histórico", "Downloads offline"), icons.map { it.contentDescription.toString() })
                assertEquals(listOf(false, true, false, false), icons.map { it.isSelected })
                icons.forEach { assertNotNull(it.tooltipText); it.performClick() }
                assertEquals(listOf("discover", "list", "history", "downloads"), destinations)
            }
            capture("navigation-icons")
        }
    }
    @Test fun detailIconsRemainUsableWithLargerFonts() {
        val detail = Detail(Series("test", "O Marido Rejeitado é o Rei Oculto", "Uma história para descobrir.", tags = listOf("Drama")),
            (1..12).map { Episode(it, "Episódio $it", true, "", "", false) })
        var played = 0; var saved = 0; var closed = 0
        ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
            val images = Images()
            try {
                scenario.onActivity { activity ->
                    val config = Configuration(activity.resources.configuration).apply { fontScale = 1.3f }
                    val context = android.view.ContextThemeWrapper(activity, studio.narto.android.R.style.NartoTheme).apply { applyOverrideConfiguration(config) }
                    val root = DetailScreen(context, detail, false, Progress("test", 3, 12.0, 100.0, false, System.currentTimeMillis()), images, { closed++ }, { saved++ }, { played = it }).root
                    activity.setContentView(root)
                    val all = views(root)
                    val labels = all.filterIsInstance<android.widget.TextView>().map { it.text.toString() }
                    assertEquals(1, labels.count { it == "Episódios · 12" })
                    assertFalse(labels.contains("12 episódios"))
                    val back = all.single { it.contentDescription == "Voltar" }
                    val bookmark = all.single { it.contentDescription == "Guardar na minha lista" }
                    assertTrue(back is ImageButton); assertTrue(bookmark is ImageButton)
                    assertEquals(Theme.dp(context, 48), back.minimumHeight)
                    assertNotNull(back.tooltipText); back.performClick(); bookmark.performClick()
                    val watch = all.single { it.contentDescription?.toString()?.startsWith("Reproduzir episódio ") == true }
                    assertEquals("Reproduzir episódio 3", watch.contentDescription)
                    assertSame(watch.parent, bookmark.parent)
                    watch.performClick()
                    assertEquals(1, closed); assertEquals(1, saved); assertEquals(3, played)
                    assertEquals(3, (all.single { it.tag == "synopsis-summary" } as android.widget.TextView).maxLines)
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    val watch = all.single { it.contentDescription?.toString()?.startsWith("Reproduzir episódio ") == true }
                    val bookmark = all.single { it.contentDescription == "Guardar na minha lista" }
                    val main = Rect(); val saved = Rect()
                    assertTrue(watch.getGlobalVisibleRect(main)); assertTrue(bookmark.getGlobalVisibleRect(saved))
                    assertTrue(main.right < saved.left)
                    assertTrue(kotlin.math.abs(main.centerY() - saved.centerY()) <= Theme.dp(activity, 2))
                }
                capture("detail-controls")
                scenario.onActivity { activity ->
                    views(activity.findViewById(android.R.id.content)).single { it.contentDescription == "Expandir sinopse" }.performClick()
                }
                InstrumentationRegistry.getInstrumentation().waitForIdleSync()
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    assertEquals(Int.MAX_VALUE, (all.single { it.tag == "synopsis-summary" } as android.widget.TextView).maxLines)
                    assertTrue(all.any { it.contentDescription == "Recolher sinopse" })
                }
            } finally { images.close() }
        }
    }
    @Test fun continueAfterCompletedEpisodeSelectsTheNextPlayableEpisode() {
        val detail = Detail(Series("continue-fixture", "Uma História"),
            (1..4).map { Episode(it, "Episode $it", it != 3, "", "", false, resolvedAt = 1) })
        var played = 0
        val images = Images()
        try {
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val screen = DetailScreen(activity, detail, false, Progress("continue-fixture", 2, 100.0, 100.0, true, 1),
                        images, {}, {}, { played = it })
                    activity.setContentView(screen.root)
                    val all = views(screen.root)
                    assertTrue(all.filterIsInstance<android.widget.TextView>().any { it.text.toString() == "Continuar · Ep. 4" })
                    val continuation = all.single { it.contentDescription?.toString()?.startsWith("Reproduzir episódio ") == true }
                    assertEquals("Reproduzir episódio 4", continuation.contentDescription)
                    continuation.performClick()
                    assertEquals("Continuar reset the series to episode one", 4, played)
                }
            }
        } finally { images.close() }
    }
    @Test fun playbackIconsHaveNamesAndDispatchCorrectActions() {
        var next = 0; var refresh = 0
        ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val controls = PlaybackControls(activity, null, { next++ }, { refresh++ }, {})
                activity.setContentView(controls.root)
                val icons = views(controls.root).filterIsInstance<ImageButton>()
                assertEquals(4, icons.size)
                assertTrue(icons.all { !it.contentDescription.isNullOrBlank() && it.isFocusable })
                assertFalse(icons.single { it.contentDescription == "Episódio anterior" }.isEnabled)
                icons.single { it.contentDescription == "Próximo episódio" }.performClick()
                icons.single { it.contentDescription == "Renovar ligação do vídeo" }.performClick()
                assertEquals(1, next); assertEquals(1, refresh)
            }
            capture("playback-controls")
        }
    }
}
