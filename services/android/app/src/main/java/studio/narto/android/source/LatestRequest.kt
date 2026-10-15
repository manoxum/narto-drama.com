package studio.narto.android.source

import java.util.concurrent.Executors
import java.util.concurrent.Future
import java.util.concurrent.atomic.AtomicLong

/** One replaceable request; stale work and already-posted deliveries cannot win. */
class LatestRequest(private val deliver: (() -> Unit) -> Unit, private val interrupt: () -> Unit = {}) : AutoCloseable {
    private val executor = Executors.newSingleThreadExecutor()
    private val revision = AtomicLong()
    private var pending: Future<*>? = null
    @Volatile private var closed = false
    @Synchronized fun <T> submit(work: () -> T, done: (Result<T>) -> Unit) {
        if (closed) return
        cancel()
        val expected = revision.get()
        pending = executor.submit {
            val result = runCatching(work)
            if (!closed && expected == revision.get()) deliver {
                if (!closed && expected == revision.get()) done(result)
            }
        }
    }
    @Synchronized fun cancel() {
        revision.incrementAndGet(); pending?.cancel(true); pending = null; interrupt()
    }
    @Synchronized override fun close() {
        closed = true; cancel(); executor.shutdownNow()
    }
}
