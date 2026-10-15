package studio.narto.android.pairing

import org.junit.Assert.*
import org.junit.Test
import java.net.URLEncoder

class PairingQrTest {
    private fun qr(origin: String) = "narto://pair?v=1&origin=${URLEncoder.encode(origin, "UTF-8")}&ticket=${"a".repeat(64)}"
    @Test fun onlyApprovedHttpsOriginsAccepted() {
        assertEquals("https://narto.local.com", PairingQr.parse(qr("https://narto.local.com")).origin)
        assertEquals("https://sync.narto.local.com", PairingQr.parse(qr("https://sync.narto.local.com")).origin)
        listOf("http://narto.local.com", "https://narto.local.com.evil.test", "https://user@narto.local.com",
            "https://narto.local.com:8080", "https://narto.local.com/path", "https://evil.test", "https://narto.local.com?redirect=x")
            .forEach { assertFalse("Accepted $it", runCatching { PairingQr.parse(qr(it)) }.isSuccess) }
    }
    @Test fun duplicateKeysUnknownFieldsAndInvalidTicketsRejected() {
        val good = qr("https://narto.local.com")
        listOf("$good&v=1", "$good&other=x", good.replace("v=1", "v=2"), good.replace("a".repeat(64), "abcd"),
            good.replace("narto://pair", "https://pair"), "$good#fragment")
            .forEach { assertTrue(runCatching { PairingQr.parse(it) }.isFailure) }
    }
    @Test fun privateDnsHintPreservesHttpsDomainAndRejectsUnsafeAddresses() {
        val good = qr("https://narto.local.com")
        assertEquals("192.168.100.249", PairingQr.parse("$good&address=192.168.100.249").address)
        listOf("8.8.8.8", "127.0.0.1", "169.254.169.254", "192.168.1.999", "192.168.001.2", "::1").forEach {
            assertTrue(runCatching { PairingQr.parse("$good&address=$it") }.isFailure)
        }
    }
}
