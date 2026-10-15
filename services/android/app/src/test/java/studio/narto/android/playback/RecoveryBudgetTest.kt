package studio.narto.android.playback

import org.junit.Assert.*
import org.junit.Test

class RecoveryBudgetTest {
    @Test fun decoderFallbackIsIndependentOfNetworkRecoveryAndCannotLoop() {
        val budget = RecoveryBudget()
        assertTrue(budget.request(10000))
        assertTrue(budget.decoderFailure()); assertTrue(budget.softwareFallback)
        assertFalse(budget.decoderFailure()); assertFalse(budget.request(10000))
        budget.progress(40000)
        assertFalse(budget.decoderFailure())
        budget.reset()
        assertFalse(budget.softwareFallback); assertTrue(budget.decoderFailure())
    }
    @Test fun consecutiveFailuresCannotCreateARenewalLoop() {
        val budget = RecoveryBudget()
        assertTrue(budget.request(10000))
        repeat(10) { assertFalse(budget.request(10000)) }
        budget.progress(39999)
        assertFalse(budget.request(39999))
        budget.progress(40000)
        assertTrue(budget.request(40000))
        assertFalse(budget.request(40000))
    }
    @Test fun explicitPlaybackCanRetryButPausedTimeCannotResetTheBudget() {
        val budget = RecoveryBudget()
        assertTrue(budget.request(12000))
        repeat(60) { budget.progress(12000) }
        assertFalse(budget.request(12000))
        budget.reset()
        assertTrue(budget.request(12000))
    }
}
