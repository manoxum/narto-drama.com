package studio.narto.android.offline

import org.junit.Assert.*
import org.junit.Test

class RetentionPolicyTest {
    @Test fun completedPreloadsExpireExactlyAtFortyEightHours() {
        val watched = 1000L
        val deadline = watched + DownloadPolicy.WATCHED_RETENTION_MS
        assertFalse(DownloadPolicy.expired(false, watched, deadline - 1))
        assertTrue(DownloadPolicy.expired(false, watched, deadline))
        assertTrue(DownloadPolicy.expired(false, watched, deadline + 1))
        assertFalse(DownloadPolicy.expired(true, watched, deadline + 1))
        assertFalse(DownloadPolicy.expired(false, 0, deadline + 1))
        assertFalse(DownloadPolicy.expired(false, deadline + 1, watched))
    }
}
