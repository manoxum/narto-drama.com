package studio.narto.android.offline

import android.net.Uri
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.ByteArrayDataSource
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.*
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.util.UUID

@androidx.media3.common.util.UnstableApi
class ProtectedEvictorTest {
    @Test fun spacePressureEvictsTemporaryDataAndNeverPinnedDownloads() {
        val context = InstrumentationRegistry.getInstrumentation().targetContext
        val directory = File(context.cacheDir, "evict-test-" + UUID.randomUUID())
        val protected = mutableSetOf("saved")
        val evicted = mutableListOf<String>()
        val cache = SimpleCache(directory, ProtectedEvictor(10, { it in protected }, { evicted.add(it) }), StandaloneDatabaseProvider(context))
        val factory = CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory { ByteArrayDataSource(byteArrayOf(1, 2, 3, 4)) }
        fun write(key: String) {
            CacheWriter(factory.createDataSource(), DataSpec.Builder().setUri(Uri.parse("memory:$key")).setKey(key).setLength(4).build(), null, null).cache()
        }
        try {
            write("saved"); write("temporary"); write("fresh")
            assertTrue(cache.isCached("saved", 0, 4)); assertTrue(cache.isCached("fresh", 0, 4))
            assertFalse(cache.isCached("temporary", 0, 4)); assertEquals(listOf("temporary"), evicted)
            protected.add("fresh")
            var refused = false
            try { write("overflow") } catch (_: Cache.CacheException) { refused = true }
            assertTrue("Cache exceeded its budget by deleting a pinned download", refused)
            assertTrue(cache.isCached("saved", 0, 4)); assertTrue(cache.isCached("fresh", 0, 4))
        } finally { cache.release(); directory.deleteRecursively() }
    }
}
