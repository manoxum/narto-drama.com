package studio.narto.android.playback

import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.test.core.app.ActivityScenario
import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.screen.ScreenHostActivity

class PlaybackStatusTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    @Test fun loadingAndRecoveryUseVisualFeedbackAndFailureOffersRetry() {
        var retries = 0
        ActivityScenario.launch(ScreenHostActivity::class.java).use { scenario ->
            scenario.onActivity { activity ->
                val status = PlaybackStatus(activity) { retries++ }
                activity.setContentView(status.root)
                assertTrue(views(status.root).none { it is TextView })
                val spinner = views(status.root).filterIsInstance<android.widget.ProgressBar>().single()
                assertEquals(View.VISIBLE, spinner.visibility)
                assertEquals("A carregar o vídeo", spinner.contentDescription)
                status.ready(); assertEquals(View.GONE, status.root.visibility)
                status.loading(true)
                assertEquals(View.VISIBLE, status.root.visibility)
                assertEquals("A recuperar a reprodução", spinner.contentDescription)
                status.failed()
                assertEquals(View.GONE, spinner.visibility)
                views(status.root).single { it.contentDescription == "Reprodução interrompida. Tocar para tentar novamente" }.performClick()
                assertEquals(1, retries)
                status.ready(); assertEquals(View.GONE, status.root.visibility)
            }
        }
    }
}
