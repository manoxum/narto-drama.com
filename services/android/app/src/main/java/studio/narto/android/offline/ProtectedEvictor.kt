package studio.narto.android.offline

import androidx.media3.datasource.cache.Cache
import androidx.media3.datasource.cache.CacheEvictor
import androidx.media3.datasource.cache.CacheSpan
import java.util.TreeSet

@androidx.media3.common.util.UnstableApi
class ProtectedEvictor(private val limit: Long, private val protected: (String) -> Boolean, private val evicted: (String) -> Unit = {}) : CacheEvictor {
    private val spans = TreeSet(compareBy<CacheSpan> { it.lastTouchTimestamp }.thenBy { it.key }.thenBy { it.position })
    override fun requiresCacheSpanTouches() = true
    override fun onCacheInitialized() {}
    override fun onSpanAdded(cache: Cache, span: CacheSpan) { spans.add(span) }
    override fun onSpanRemoved(cache: Cache, span: CacheSpan) { spans.remove(span) }
    override fun onSpanTouched(cache: Cache, oldSpan: CacheSpan, newSpan: CacheSpan) { spans.remove(oldSpan); spans.add(newSpan) }
    override fun onStartFile(cache: Cache, key: String, position: Long, length: Long) {
        val needed = if (length < 0) 5L * 1024 * 1024 else length
        while (cache.cacheSpace + needed > limit) {
            val oldest = spans.firstOrNull { !protected(it.key) }
                ?: throw Cache.CacheException("Sem espaço: remove downloads guardados.")
            cache.removeSpan(oldest)
            evicted(oldest.key)
        }
    }
}
