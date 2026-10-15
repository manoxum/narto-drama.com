package studio.narto.android.source

import java.util.concurrent.CountDownLatch
import java.util.concurrent.LinkedBlockingQueue
import java.util.concurrent.TimeUnit
import org.junit.Assert.*
import org.junit.Test

class LatestRequestTest {
    @Test fun stalePostedResultCannotReplaceNewQuery() {
        val deliveries = LinkedBlockingQueue<() -> Unit>()
        val rendered = mutableListOf<String>()
        LatestRequest({ deliveries.add(it) }).use { work ->
            work.submit({ "old" }) { rendered.add(it.getOrThrow()) }
            val old = deliveries.poll(2, TimeUnit.SECONDS)!!
            work.submit({ "new" }) { rendered.add(it.getOrThrow()) }
            val fresh = deliveries.poll(2, TimeUnit.SECONDS)!!
            fresh(); old()
            assertEquals(listOf("new"), rendered)
        }
    }
    @Test fun typingReplacesRunningWorkAndNavigationCancelsDelivery() {
        val started = CountDownLatch(1)
        val interrupted = CountDownLatch(1)
        val deliveries = LinkedBlockingQueue<() -> Unit>()
        val rendered = mutableListOf<String>()
        LatestRequest({ deliveries.add(it) }).use { work ->
            work.submit({
                started.countDown()
                try { CountDownLatch(1).await(); "old" }
                catch (e: InterruptedException) { interrupted.countDown(); throw e }
            }) { rendered.add("unexpected") }
            assertTrue(started.await(2, TimeUnit.SECONDS))
            work.submit({ "new" }) { rendered.add(it.getOrThrow()) }
            assertTrue(interrupted.await(2, TimeUnit.SECONDS))
            val fresh = deliveries.poll(2, TimeUnit.SECONDS)!!
            work.cancel(); fresh()
            assertTrue(rendered.isEmpty())
        }
    }
    @Test fun slowRemoteSearchDoesNotQueueForegroundWork() {
        val started = CountDownLatch(1)
        val foreground = CountDownLatch(1)
        LatestRequest({ it() }).use { remote ->
            LatestRequest({ it() }).use { local ->
                remote.submit({ started.countDown(); CountDownLatch(1).await() }) {}
                assertTrue(started.await(2, TimeUnit.SECONDS))
                local.submit({ "local result" }) { foreground.countDown() }
                assertTrue(foreground.await(2, TimeUnit.SECONDS))
            }
        }
    }
}
