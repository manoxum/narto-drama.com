package studio.narto.android.playback

import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.TextView
import androidx.media3.common.Player
import androidx.media3.common.PlaybackException
import androidx.media3.datasource.HttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.test.core.app.ActivityScenario
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Assume.assumeTrue
import org.junit.Test
import studio.narto.android.MainActivity

@androidx.media3.common.util.UnstableApi
class SustainedPlaybackTest {
    private fun views(root: View): List<View> = listOf(root) + if (root is ViewGroup)
        (0 until root.childCount).flatMap { views(root.getChildAt(it)) } else emptyList()
    private fun waitFor(scenario: ActivityScenario<MainActivity>, action: (List<View>) -> Boolean) {
        repeat(180) {
            var done = false
            scenario.onActivity { done = action(views(it.findViewById(android.R.id.content))) }
            if (done) return
            Thread.sleep(250)
        }
        fail("Episode 1 did not start")
    }
    @Test fun dubbedEpisodeOneFinishesWithoutPermanentStall() {
        assumeTrue(InstrumentationRegistry.getArguments().getString("live_source") == "1")
        ActivityScenario.launch(MainActivity::class.java).use { scenario ->
            scenario.onActivity { activity -> views(activity.findViewById(android.R.id.content)).filterIsInstance<EditText>().single().setText("meu dom da riqueza dublado") }
            waitFor(scenario) { list ->
                list.filterIsInstance<TextView>().firstOrNull { it.text.toString() == "Meu Dom da Riqueza(Dublado)" }?.let {
                    (it.parent as View).performClick(); true
                } ?: false
            }
            waitFor(scenario) { list -> list.firstOrNull { it.contentDescription == "Episódio 1" }?.let { it.performClick(); true } ?: false }
            waitFor(scenario) { list ->
                val player = list.filterIsInstance<PlayerView>().firstOrNull()?.player as? ExoPlayer
                (list.firstOrNull { it.contentDescription == "Reproduzir próximo episódio automaticamente" } as? android.widget.Switch)?.isChecked = false
                val start = InstrumentationRegistry.getArguments().getString("start_ms")?.toLong() ?: 0L
                if (player != null) { player.seekTo(start); true } else false
            }
            var previous = -1L; var stuck = 0; var started = false
            repeat(260) {
                var ended = false
                scenario.onActivity { activity ->
                    val all = views(activity.findViewById(android.R.id.content))
                    (all.firstOrNull { it.contentDescription == "Reproduzir próximo episódio automaticamente" } as? android.widget.Switch)?.isChecked = false
                    val view = all.filterIsInstance<PlayerView>().firstOrNull()
                    assertNotNull("Player closed at ${previous}ms before the episode finished", view)
                    val player = view!!.player as ExoPlayer
                    val error = player.playerError
                    val response = generateSequence(error as Throwable?) { it.cause }.filterIsInstance<HttpDataSource.InvalidResponseCodeException>().firstOrNull()
                    // A recoverable source error may precede the bounded renewal. The
                    // invariant is eventual progress/end, never a permanent stop.
                    if (error != null) assertTrue("Unsupported playback failure: ${error.errorCodeName}", error.errorCode in setOf(
                        PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS, PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                        PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT, PlaybackException.ERROR_CODE_DECODING_FAILED,
                        PlaybackException.ERROR_CODE_DECODER_INIT_FAILED))
                    val position = player.currentPosition
                    if (player.isPlaying) started = true
                    if (started && position == previous && player.playbackState != Player.STATE_ENDED) stuck++ else stuck = 0
                    assertTrue("Permanent stall at ${position}ms, buffer=${player.totalBufferedDuration}ms, state=${player.playbackState}, HTTP=${response?.responseCode}, video=${player.videoFormat?.width}x${player.videoFormat?.height}", stuck < 15)
                    previous = position
                    ended = player.playbackState == Player.STATE_ENDED
                }
                if (ended) return
                Thread.sleep(1000)
            }
            fail("Episode 1 did not finish")
        }
    }
}
