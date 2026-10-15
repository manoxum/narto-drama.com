package studio.narto.android.offline

import org.junit.Assert.assertEquals
import org.junit.Test

class DownloadSizeTest {
    @Test fun librarySizesUseReadableUnitsWithPortugueseDecimals() {
        assertEquals("0,0 MB", downloadSize(0))
        assertEquals("16,5 MB", downloadSize(16L * 1024 * 1024 + 512 * 1024))
        assertEquals("1,0 GB", downloadSize(1024L * 1024 * 1024))
    }
}
