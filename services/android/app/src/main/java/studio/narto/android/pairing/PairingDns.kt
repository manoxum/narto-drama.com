package studio.narto.android.pairing

import java.net.InetAddress
import okhttp3.Dns

// A QR may name a private route while TLS still validates the original HTTPS hostname.
class PairingDns(private val host: String, private val address: String?) : Dns {
    override fun lookup(hostname: String): List<InetAddress> {
        if (hostname == host && address != null && PairingQr.privateAddress(address)) {
            return listOf(InetAddress.getByAddress(address.split(".").map { it.toInt().toByte() }.toByteArray()))
        }
        return Dns.SYSTEM.lookup(hostname)
    }
}
