package studio.narto.android.screen

import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import studio.narto.android.MainActivity

/** Exercises the actual text watcher and catalog update on the device's cached catalog. */
@androidx.media3.common.util.UnstableApi
@RunWith(AndroidJUnit4::class)
class SearchResponsivenessTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()

    private fun await(scenario: ActivityScenario<MainActivity>, condition: (List<View>) -> Boolean) {
        val deadline = SystemClock.elapsedRealtime() + 6000
        while (SystemClock.elapsedRealtime() < deadline) {
            var ready = false
            scenario.onActivity { ready = condition(views(it.findViewById(android.R.id.content))) }
            if (ready) return
            Thread.sleep(50)
        }
        org.junit.Assert.fail("Search or navigation did not finish within 6 seconds")
    }
    @Test fun typingDoesNotBlockMainThread() {
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            var duration = 0L
            scenario.onActivity { activity ->
                val input = views(activity.findViewById(android.R.id.content)).filterIsInstance<EditText>().single()
                val start = SystemClock.elapsedRealtime()
                input.setText("rejeitando as cindo destinadas")
                duration = SystemClock.elapsedRealtime() - start
            }
            assertTrue("Search blocked the UI thread for ${duration}ms (budget 250ms)", duration < 250)
            await(scenario) { list -> list.filterIsInstance<TextView>().any { it.text.toString() == "Resultados" } }
            scenario.onActivity { activity ->
                val all = views(activity.findViewById(android.R.id.content))
                val input = all.filterIsInstance<EditText>().single()
                val start = SystemClock.elapsedRealtime()
                listOf("o marido", "amor", "rainha", "rejeitando as cindo destinadas").forEach(input::setText)
                all.single { it.contentDescription == "Minha lista" }.performClick()
                duration = SystemClock.elapsedRealtime() - start
            }
            assertTrue("Rapid input/navigation blocked the UI for ${duration}ms", duration < 250)
            await(scenario) { list -> list.filterIsInstance<TextView>().any { it.text.toString() == "Minha lista" } }
            scenario.onActivity { activity ->
                assertTrue(views(activity.findViewById(android.R.id.content)).filterIsInstance<EditText>().single().text.isEmpty())
            }
        }
    }
}
