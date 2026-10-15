package studio.narto.android.offline

import org.junit.Assert.*
import org.junit.Test
import studio.narto.android.model.Episode

class DownloadPolicyTest {
    @Test fun nextWindowContainsOnlyFivePlayableEpisodesAfterCurrent() {
        val episodes = (1..12).reversed().map { Episode(it, "$it", it != 5, "", "", false) }
        assertEquals(listOf(4, 6, 7, 8, 9), DownloadPolicy.next(episodes, 3).map { it.number })
        assertEquals(emptyList<Int>(), DownloadPolicy.next(episodes, 12).map { it.number })
    }
}
