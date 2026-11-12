package studio.narto.android.detail

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.*
import studio.narto.android.offline.OfflineStore
import studio.narto.android.screen.*
import java.io.File
import java.util.UUID

@androidx.media3.common.util.UnstableApi
class DetailFeaturesTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup) (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    @Test fun sourceShortcutHandlesAnUnavailableBrowserWithoutLeavingTheScreen() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        var attempts = 0
        val context = object : android.content.ContextWrapper(instrumentation.targetContext) {
            override fun startActivity(intent: android.content.Intent) {
                attempts++
                throw android.content.ActivityNotFoundException("No browser")
            }
        }
        instrumentation.runOnMainSync { SeriesSource.open(context, Series("fixture", "Story")) }
        assertEquals(1, attempts)
    }
    @Test fun expandedSynopsisSharingOrderingPaginationAndOfflineDotsWorkWithLargerFonts() {
        val instrumentation = InstrumentationRegistry.getInstrumentation()
        val context = instrumentation.targetContext
        val name = "detail-features-${UUID.randomUUID()}"
        val preferences = context.getSharedPreferences(name, 0); val store = OfflineStore(context, name)
        val images = Images { _, image -> image.setImageDrawable(android.graphics.drawable.GradientDrawable(
            android.graphics.drawable.GradientDrawable.Orientation.TL_BR, intArrayOf(android.graphics.Color.rgb(77, 37, 54), Theme.panel))) }
        val detail = Detail(Series("fixture", "Meu Dom da Riqueza", "Uma história de família, destino e riqueza. ".repeat(25), "fixture:poster", listOf("Romance"), 30,
            year = 2026, audio = "dubbed", status = "ongoing"), (1..30).map {
                Episode(it, "Episode $it", it != 4 && it != 5, "", "", false, resolvedAt = if (it == 5) 0 else 1)
            })
        var played = 0; var shares = 0; var follows = 0
        var opened: android.content.Intent? = null
        try {
            store.save("fixture", detail.episodes[1], true, "ready", 1024)
            store.save("fixture", detail.episodes[2], false, "ready", 1024)
            store.save("fixture", detail.episodes[3], false, "downloading", 128)
            ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
                scenario.onActivity { activity ->
                    val config = android.content.res.Configuration(activity.resources.configuration).apply { fontScale = 1.3f }
                    val styled = object : android.view.ContextThemeWrapper(activity, studio.narto.android.R.style.NartoTheme) {
                        override fun startActivity(intent: android.content.Intent) { opened = intent }
                    }.apply { applyOverrideConfiguration(config) }
                    val screen = DetailScreen(styled, detail, false, Progress("fixture", 2, 10.0, 80.0, false, 1), images, {}, { follows++ }, { played = it }, { shares++ }, store, preferences)
                    val p = Theme.dp(activity, 18); screen.root.setPadding(p, p, p, p)
                    activity.setContentView(screen.root)
                    val all = views(screen.root)
                    assertEquals(1, all.filterIsInstance<TextView>().count { it.text.toString() == "Episódios · 30" })
                    assertTrue(all.filterIsInstance<TextView>().any { it.text.toString().contains("2026 · Dublado · Em lançamento") })
                    assertEquals(24, all.count { it.tag?.toString()?.startsWith("episode-row:") == true })
                    val pinned = all.single { it.tag == "episode-row:2" }
                    val temporary = all.single { it.tag == "episode-row:3" }
                    assertTrue(views(pinned).single { it.tag == "offline-dot" }.isSelected)
                    assertFalse(views(temporary).single { it.tag == "offline-dot" }.isSelected)
                    assertEquals(View.VISIBLE, views(temporary).single { it.tag == "offline-dot" }.visibility)
                    assertFalse(all.single { it.tag == "episode-row:4" }.isEnabled)
                    val pending = all.single { it.tag == "episode-row:5" }
                    assertTrue(pending.isEnabled); pending.performClick(); assertEquals(5, played)
                    pinned.performClick(); assertEquals(2, played)
                    val source = all.single { it.contentDescription == "Abrir no Narto Drama" }
                    assertEquals(source.contentDescription, source.tooltipText)
                    assertTrue(source.minimumWidth >= Theme.dp(styled, 48)); assertTrue(source.minimumHeight >= Theme.dp(styled, 48))
                    source.performClick()
                    assertEquals(android.content.Intent.ACTION_VIEW, opened?.action)
                    assertEquals("https://narto-drama.com/detail/watch/fixture?lang=pt-PT", opened?.dataString)
                    assertTrue(opened!!.hasCategory(android.content.Intent.CATEGORY_BROWSABLE))
                    assertNull(opened?.extras)
                    all.single { it.contentDescription == "Partilhar série" }.performClick(); assertEquals(1, shares)
                    all.single { it.contentDescription == "Guardar na minha lista" }.performClick(); assertEquals(1, follows)
                    all.single { it.contentDescription == "Expandir sinopse" }.performClick()
                    assertEquals(Int.MAX_VALUE, (all.single { it.tag == "synopsis-summary" } as TextView).maxLines)
                    views(screen.root).single { it.contentDescription == "Recolher sinopse" }.performClick()
                    assertEquals(3, (all.single { it.tag == "synopsis-summary" } as TextView).maxLines)
                }
                instrumentation.waitForIdleSync(); instrumentation.uiAutomation.waitForIdle(300, 3000)
                val bitmap = instrumentation.uiAutomation.takeScreenshot()
                File(context.cacheDir, "detail-tomato-adapted.png").outputStream().use { bitmap.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }; bitmap.recycle()
                scenario.onActivity { activity ->
                    var all = views(activity.findViewById(android.R.id.content))
                    all.single { it.contentDescription == "Mostrar mais recentes primeiro" }.performClick()
                    all = views(activity.findViewById(android.R.id.content))
                    assertEquals("episode-row:30", all.first { it.tag?.toString()?.startsWith("episode-row:") == true }.tag)
                    all.single { it.contentDescription == "Ver mais episódios" || it is TextView && it.text.toString() == "Ver mais episódios" }.performClick()
                    all = views(activity.findViewById(android.R.id.content))
                    assertEquals(30, all.count { it.tag?.toString()?.startsWith("episode-row:") == true })
                    all.single { it.contentDescription == "Mostrar grelha de episódios" }.performClick()
                    all = views(activity.findViewById(android.R.id.content))
                    assertEquals(0, all.count { it.tag?.toString()?.startsWith("episode-row:") == true })
                    assertTrue(all.any { it.contentDescription == "Mostrar lista de episódios" })
                    assertTrue(preferences.getBoolean("grid", false)); assertTrue(preferences.getBoolean("descending", false))
                    val reopened = DetailEpisodes(activity, detail, null, images, { played = it }, store, preferences)
                    assertTrue(views(reopened.root).any { it.contentDescription == "Mostrar lista de episódios" })
                    assertEquals("Episódio 30", views(reopened.root).first { it.contentDescription?.toString()?.startsWith("Episódio ") == true }.contentDescription)
                }
            }
        } finally { images.close(); context.deleteSharedPreferences(name) }
    }
}
