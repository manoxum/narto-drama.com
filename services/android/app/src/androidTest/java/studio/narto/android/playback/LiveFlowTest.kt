package studio.narto.android.playback

import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith
import studio.narto.android.MainActivity

@androidx.media3.common.util.UnstableApi
@RunWith(AndroidJUnit4::class)
class LiveFlowTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun waitFor(scenario: ActivityScenario<MainActivity>, seconds: Int = 40, predicate: (List<View>) -> Boolean) {
        val deadline = System.currentTimeMillis() + seconds * 1000
        while (System.currentTimeMillis() < deadline) {
            var found = false
            scenario.onActivity { found = predicate(views(it.findViewById(android.R.id.content))) }
            if (found) return
            Thread.sleep(250)
        }
        fail("Narto flow did not reach the expected state")
    }
    private fun testTitle(query: String, title: String) {
        assumeTrue(InstrumentationRegistry.getArguments().getString("live_source") == "1")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> views(activity.findViewById(android.R.id.content)).filterIsInstance<EditText>().single().setText(query) }
            waitFor(scenario) { list -> list.filterIsInstance<TextView>().any { it.text.toString() == title } }
            scenario.onActivity { activity ->
                val card = views(activity.findViewById(android.R.id.content)).filterIsInstance<TextView>().first { it.text.toString() == title }
                (card.parent as View).performClick()
            }
            waitFor(scenario) { list -> list.any { it.contentDescription?.toString()?.startsWith("Reproduzir episódio ") == true } }
            scenario.onActivity { activity -> views(activity.findViewById(android.R.id.content)).first { it.contentDescription?.toString()?.startsWith("Reproduzir episódio ") == true }.performClick() }
            var playedEpisode = 1
            waitFor(scenario, 60) { list ->
                val player = list.filterIsInstance<PlayerView>().firstOrNull()?.player as? ExoPlayer
                val ready = player != null && player.currentPosition > 12000 && (player.videoDecoderCounters?.renderedOutputBufferCount ?: 0) > 0
                if (ready) playedEpisode = checkNotNull(player?.currentMediaItem).mediaId.substringAfterLast(":").toInt()
                ready
            }
            scenario.recreate()
            waitFor(scenario, 40) { list ->
                val player = list.filterIsInstance<PlayerView>().firstOrNull()?.player as? ExoPlayer
                player != null && player.playWhenReady && player.currentPosition > 10000 && (player.videoDecoderCounters?.renderedOutputBufferCount ?: 0) > 0
            }
            scenario.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
            waitFor(scenario) { list -> list.filterIsInstance<TextView>().any { it.text.toString().startsWith("Continuar") } }
            scenario.onActivity { activity -> activity.onBackPressedDispatcher.onBackPressed() }
            waitFor(scenario) { list -> list.filterIsInstance<TextView>().any { it.text.toString().startsWith("Ep. $playedEpisode ·") } }
        }
    }
    @Test fun reportedPatrimonioTitleRendersAndResumes() = testTitle("patrimonio secreto dublado", "Patrimônio Secreto(Dublado)")
    @Test fun reportedMovieboxTitleUsesRenewalAndPlays() = testTitle("mudar pro interior casar com um bilionario", "Mudar pro Interior, Casar com um Bilionário!")
    @Test fun reportedStepfatherHevcTitleRendersAndResumes() = testTitle("dublado eu nao serei padrasto", "(Dublado)Eu Não Serei Padrasto!")
    @Test fun reportedDubbedWealthTitlePlaysAndSavesHistory() = testTitle("meu dom da riqueza dublado", "Meu Dom da Riqueza(Dublado)")
    @Test fun typoSearchAndDirectPlayback() = testTitle("rejeitando as cindo destinadas", "Rejeitando as Cinco Destinadas")
    @Test fun reportedHlsTitlePlaysAndSavesHistory() = testTitle("o marido rejeitado e o rei oculto", "O Marido Rejeitado é o Rei Oculto")
}
