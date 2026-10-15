package studio.narto.android.playback

import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Episode
import studio.narto.android.model.Progress

class ContinueEpisodeTest {
    private val episodes = listOf(1, 2, 3, 4).map { Episode(it, "Episode $it", it != 3, "", "", false) }
    private fun progress(number: Int, completed: Boolean) = Progress("story", number, if (completed) 100.0 else 40.0, 100.0, completed, 1)
    @Test fun incompleteEpisodeIsResumed() { assertEquals(2, ContinueEpisode.choose(episodes, progress(2, false))?.number) }
    @Test fun completedEpisodeContinuesAtNextPlayableEpisodeInsteadOfOne() { assertEquals(4, ContinueEpisode.choose(episodes, progress(2, true))?.number) }
    @Test fun finalCompletedEpisodeCanBeReplayedInsteadOfResettingTheSeries() { assertEquals(4, ContinueEpisode.choose(episodes, progress(4, true))?.number) }
    @Test fun nearlyFinishedProgressAlsoAdvances() { assertEquals(4, ContinueEpisode.choose(episodes, progress(2, false).copy(position = 96.0))?.number) }
    @Test fun noHistoryStartsAtTheFirstPlayableEpisodeInOrder() { assertEquals(1, ContinueEpisode.choose(episodes.reversed(), null)?.number) }
}
