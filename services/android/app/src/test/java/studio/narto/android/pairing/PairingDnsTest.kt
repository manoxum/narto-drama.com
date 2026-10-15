package studio.narto.android.pairing

import org.junit.Assert.assertEquals
import org.junit.Test
import java.net.URI

class PairingDnsTest {
    @Test fun onlyNetworkResolutionChangesWhileHttpsAuthorityStaysIntact() {
        val qr = PairingQr.parse("narto://pair?v=1&origin=https%3A%2F%2Fnarto.local.com&ticket=${"a".repeat(64)}&address=192.168.100.249")
        val uri = URI(qr.origin)
        val resolved = PairingDns(uri.host, qr.address).lookup(uri.host)
        assertEquals("192.168.100.249", resolved.single().hostAddress)
        assertEquals("https", uri.scheme)
        assertEquals("narto.local.com", uri.host)
    }
}
