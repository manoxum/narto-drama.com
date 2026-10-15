package studio.narto.android.offline

import org.junit.Assert.*
import org.junit.Test

class PreloadScheduleTest {
    @Test fun failedWindowRetriesAtTheDeadlineWithoutChangingThePreference() {
        val schedule = PreloadSchedule()
        assertTrue(schedule.prepare(true, true, listOf(null), 0))
        assertFalse(schedule.prepare(true, true, listOf("failed"), 59999))
        assertTrue(schedule.prepare(true, true, listOf("failed"), 60000))
        assertFalse(schedule.prepare(true, true, listOf("failed"), 60001))
    }
    @Test fun readyActiveAndStorageFailuresDoNotRestart() {
        val schedule = PreloadSchedule()
        schedule.prepare(true, true, listOf(null), 0)
        assertFalse(schedule.prepare(true, true, listOf("ready", "queued", "downloading", "Sem espaço"), 60000))
        assertTrue(schedule.prepare(true, true, listOf("paused"), 60001))
    }
    @Test fun disabledAndMobileNeverScheduleAndWifiReturnResumesImmediately() {
        val schedule = PreloadSchedule()
        assertFalse(schedule.prepare(false, true, listOf(null), 0))
        assertFalse(schedule.prepare(true, false, listOf(null), 1))
        assertTrue(schedule.prepare(true, true, listOf(null), 2))
        assertFalse(schedule.prepare(true, false, listOf("failed"), 3))
        assertTrue(schedule.prepare(true, true, listOf("failed"), 4))
        assertFalse(schedule.prepare(false, true, listOf("failed"), 5))
    }
}
