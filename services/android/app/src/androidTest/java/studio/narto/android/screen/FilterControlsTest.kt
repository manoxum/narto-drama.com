package studio.narto.android.screen

import android.app.AlertDialog
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.ListView
import android.widget.Spinner
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.browse.CatalogFilters
import studio.narto.android.browse.CatalogFacets

class FilterControlsTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    @Test fun committingFiltersIsExplicitAndTheCatalogActionIsIconOnly() {
        var result: CatalogFilters? = null
        val instrument = InstrumentationRegistry.getInstrumentation()
        lateinit var dialog: AlertDialog
        ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                dialog = FilterSheet(activity, CatalogFilters(), CatalogFacets(listOf("Romance"), listOf(2025))) { result = it }.show()
            }
            instrument.waitForIdleSync()
            scenario.onActivity {
                val all = views(dialog.window!!.decorView)
                val spinners = all.filterIsInstance<Spinner>()
                spinners.single { it.contentDescription == "Dublagem" }.setSelection(1)
                spinners.single { it.contentDescription == "Ano" }.setSelection(1)
                spinners.single { it.contentDescription == "Estado" }.setSelection(1)
                spinners.single { it.contentDescription == "Ordenar" }.setSelection(5)
                assertNull(result)
            }
            instrument.waitForIdleSync()
            scenario.onActivity { activity ->
                views(dialog.window!!.decorView).single { it.contentDescription == "Aplicar" }.performClick()
                assertEquals(CatalogFilters(audio = "dubbed", year = 2025, status = "completed", sort = "longest"), result)
                val images = Images()
                try {
                    var opened = false
                    val screen = CatalogScreen(activity, images, "", "discover", {}, {}, {}, {}, {}, { opened = true })
                    activity.setContentView(screen.root)
                    screen.filters(result!!, CatalogFacets())
                    val icon = views(screen.root).single { it.contentDescription == "Filtros e ordenação: 3 ativos" }
                    assertTrue(icon is android.widget.ImageButton); icon.performClick(); assertTrue(opened)
                } finally { images.close() }
            }
        }
    }
    @Test fun genreSelectionSurvivesSearchingAndCanBeCancelled() {
        var result: Set<String>? = null
        val instrument = InstrumentationRegistry.getInstrumentation()
        lateinit var dialog: AlertDialog
        lateinit var search: EditText
        lateinit var list: ListView
        ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                dialog = GenrePicker(activity, listOf("Romance", "Fantasia", "Vingança"), setOf("Romance")) { result = it }.show()
                val all = views(dialog.window!!.decorView)
                search = all.filterIsInstance<EditText>().single()
                list = all.filterIsInstance<ListView>().single()
                search.setText("ving")
            }
            instrument.waitForIdleSync()
            scenario.onActivity {
                val row = list.getChildAt(0)
                assertNotNull(row)
                list.performItemClick(row, 0, list.adapter.getItemId(0))
                search.setText("")
            }
            instrument.waitForIdleSync()
            scenario.onActivity { dialog.getButton(AlertDialog.BUTTON_POSITIVE).performClick() }
            instrument.waitForIdleSync()
            scenario.onActivity { activity ->
                assertEquals(setOf("Romance", "Vingança"), result)
                GenrePicker(activity, listOf("Romance"), emptySet()) { result = it }.show().getButton(AlertDialog.BUTTON_NEGATIVE).performClick()
                assertEquals(setOf("Romance", "Vingança"), result)
            }
        }
    }
}
