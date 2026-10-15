package studio.narto.android.source

import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Call
import java.io.IOException
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference
import java.util.concurrent.atomic.AtomicBoolean

class SourceHttp(private val timeoutSeconds: Long = 30, private val maxAttempts: Int = 3) {
    private val http = OkHttpClient.Builder().followRedirects(false).followSslRedirects(false)
        .connectTimeout(10, TimeUnit.SECONDS).readTimeout(25, TimeUnit.SECONDS)
        .callTimeout(timeoutSeconds, TimeUnit.SECONDS).build()
    private val active = AtomicReference<Call?>()
    private val closed = AtomicBoolean()
    fun cancel() { active.get()?.cancel() }
    fun close() {
        if (!closed.compareAndSet(false, true)) return
        cancel()
        // TLS close_notify can write to the socket: eviction must never run on UI.
        http.dispatcher.executorService.execute { http.connectionPool.evictAll() }
        http.dispatcher.executorService.shutdown()
    }
    companion object {
        private var nextRequest = 0L
        @Synchronized private fun reserve(): Long {
            val now = System.nanoTime()
            val slot = maxOf(now, nextRequest)
            nextRequest = slot + TimeUnit.SECONDS.toNanos(1)
            return slot - now
        }
    }
    fun get(url: String, json: Boolean = false): String {
        check(!closed.get())
        require(Policy.source(url))
        val deadline = System.nanoTime() + TimeUnit.SECONDS.toNanos(timeoutSeconds)
        var target = url
        var redirects = 0
        var attempts = 0
        while (true) {
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            val wait = reserve()
            if (System.nanoTime() + wait >= deadline) throw SourceFailure("A fonte demorou a responder. Tenta novamente.")
            if (wait > 0) TimeUnit.NANOSECONDS.sleep(wait)
            // Request the same public CDN representation as the Go source adapter.
            val request = Request.Builder().url(target).header("User-Agent", "NartoStudio/0.1 (personal catalog; bounded fetch)")
                .header("Accept", if (json) "application/json" else "text/html")
            if (json) request.header("X-Requested-With", "XMLHttpRequest")
            val call = http.newCall(request.build())
            call.timeout().deadlineNanoTime(deadline)
            active.set(call)
            try {
                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                call.execute().use { response ->
                    if (response.code in listOf(301, 302, 303, 307, 308)) {
                        val next = response.header("Location")?.let { response.request.url.resolve(it)?.toString() }
                        if (next == null || !Policy.source(next) || ++redirects > 3)
                            throw SourceFailure("Redirecionamento da fonte não permitido")
                        target = next
                    } else if (response.code in listOf(500, 502, 503, 504) && ++attempts < maxAttempts) {
                        // Retry transient source outages, retaining the shared rate limit.
                    } else {
                        if (!response.isSuccessful) throw SourceFailure("Fonte indisponível (HTTP ${response.code})")
                        val body = response.body ?: throw SourceFailure("Resposta vazia")
                        if (body.contentLength() > 8 * 1024 * 1024) throw SourceFailure("Resposta demasiado grande")
                        val source = body.source()
                        source.request(8L * 1024 * 1024 + 1)
                        val bytes = source.buffer.readByteArray()
                        if (bytes.size > 8 * 1024 * 1024) throw SourceFailure("Resposta demasiado grande")
                        return bytes.toString(Charsets.UTF_8)
                    }
                }
            } catch (e: IOException) {
                if (Thread.currentThread().isInterrupted) throw InterruptedException()
                if (++attempts >= maxAttempts || System.nanoTime() >= deadline) throw SourceFailure("Não foi possível contactar a fonte")
            } finally { active.compareAndSet(call, null) }
        }
    }
}
class SourceFailure(message: String) : Exception(message)
