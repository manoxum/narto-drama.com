package studio.narto.android.pairing

import java.net.URI
import java.net.URLDecoder

data class PairingQr(val origin: String, val ticket: String, val address: String? = null) {
    companion object {
        fun parse(raw: String): PairingQr {
            require(raw.length <= 2048)
            val uri = URI(raw)
            require(uri.scheme == "narto" && uri.host == "pair" && uri.userInfo == null && uri.port == -1 && uri.fragment == null && uri.path.isNullOrEmpty())
            val pairs = uri.rawQuery.orEmpty().split("&").map {
                val pair = it.split("=", limit = 2); require(pair.size == 2)
                URLDecoder.decode(pair[0], "UTF-8") to URLDecoder.decode(pair[1], "UTF-8")
            }
            val values = pairs.toMap()
            require(values.size == pairs.size && (values.keys == setOf("v", "origin", "ticket") || values.keys == setOf("v", "origin", "ticket", "address")) && values["v"] == "1")
            val origin = values.getValue("origin")
            require(validOrigin(origin) && values.getValue("ticket").matches(Regex("[0-9a-f]{64}")))
            val address = values["address"]
            require(address == null || privateAddress(address))
            return PairingQr(origin, values.getValue("ticket"), address)
        }
        fun privateAddress(value: String): Boolean {
            val parts = value.split(".").map { it.toIntOrNull() }
            if (parts.size != 4 || parts.any { it == null || it !in 0..255 } || parts.joinToString(".") != value) return false
            return parts[0] == 10 || (parts[0] == 172 && parts[1]!! in 16..31) || (parts[0] == 192 && parts[1] == 168)
        }
        fun validOrigin(value: String): Boolean = runCatching {
            val u = URI(value); val host = u.host?.lowercase().orEmpty()
            u.scheme == "https" && (host == "narto.local.com" || host.endsWith(".narto.local.com")) &&
                u.userInfo == null && u.port in listOf(-1, 443) && u.path in listOf("", "/") && u.query == null && u.fragment == null
        }.getOrDefault(false)
    }
}
