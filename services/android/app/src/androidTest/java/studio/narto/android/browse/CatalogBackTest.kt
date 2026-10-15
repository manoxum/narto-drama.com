package studio.narto.android.browse

import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.MainActivity
import studio.narto.android.screen.Theme

@androidx.media3.common.util.UnstableApi
class CatalogBackTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun await(scenario: ActivityScenario<MainActivity>, label: String) {
        repeat(100) {
            var found = false
            scenario.onActivity { activity -> found = activity.hasWindowFocus() && views(activity.findViewById(android.R.id.content)).any { it.contentDescription == label } }
            if (found) return
            Thread.sleep(50)
        }
        fail("Missing catalog destination: $label")
    }
    @Test fun actualActivityReturnsFromExploreWithHeaderAndAndroidBack() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { it.window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON) }
            await(scenario, "Explorar catálogo")
            repeat(2) { attempt ->
                scenario.onActivity { activity ->
                    val page = activity.findViewById<ViewGroup>(android.R.id.content).getChildAt(0)
                    assertEquals(Theme.dp(activity, 18), page.paddingLeft)
                    views(activity.findViewById(android.R.id.content)).single { it.contentDescription == "Explorar catálogo" }.performClick()
                }
                await(scenario, "Voltar ao início")
                scenario.onActivity { activity ->
                    if (attempt == 0) views(activity.findViewById(android.R.id.content)).single { it.contentDescription == "Voltar ao início" }.performClick()
                    else activity.onBackPressedDispatcher.onBackPressed()
                    assertFalse(activity.isFinishing)
                }
                await(scenario, "Explorar catálogo")
                scenario.onActivity { activity ->
                    assertFalse(activity.isFinishing)
                    assertTrue(views(activity.findViewById(android.R.id.content)).any { it.contentDescription == "Narto Studio" })
                }
            }
            InstrumentationRegistry.getInstrumentation().waitForIdleSync()
        }
    }
}
