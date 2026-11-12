package studio.narto.android.playback

import org.junit.Assert.*
import org.junit.Test

class EpisodeSwipeTest {
    private val swipe = EpisodeSwipe(56f)
    @Test fun upAdvancesAndDownReturnsOncePerGesture() {
        swipe.begin(100f, 200f)
        assertEquals(1, swipe.end(110f, 100f))
        assertEquals(0, swipe.end(110f, 100f))
        swipe.begin(100f, 200f)
        assertEquals(-1, swipe.end(100f, 300f))
    }
    @Test fun tapsShortAndDiagonalDragsDoNotChangeEpisode() {
        for ((x, y) in listOf(0f to 0f, 0f to -55f, 90f to -70f, 50f to -60f)) {
            swipe.begin(0f, 0f)
            assertEquals(0, swipe.end(x, y))
        }
    }
    @Test fun horizontalIntentCannotBecomeAnEpisodeSwipe() {
        swipe.begin(0f, 0f)
        assertFalse(swipe.move(30f, 5f))
        assertEquals(0, swipe.end(30f, -100f))
    }
    @Test fun cancellationBlocksMultitouchAndInterruptedGestures() {
        swipe.begin(0f, 0f)
        assertTrue(swipe.move(0f, -70f))
        swipe.cancel()
        assertEquals(0, swipe.end(0f, -100f))
    }
}
