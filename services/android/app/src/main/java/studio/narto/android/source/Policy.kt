package studio.narto.android.source

import java.net.URI

object Policy {
    const val BASE = "https://edge.narto-drama.com"
    val mediaHosts = setOf("wolftv.online", "nartodrama-api.online", "netshort.com", "crazymaplestudios.com", "tiktokcdn.com", "flextv.cc", "cdn-video.miniepisode.media", "tcdn-v.stardust-tv.com", "tqshort.com", "v-a.idrama.video", "sulao.montagehub.xyz",
        "narto-drama.com")
    val mediaCacheKey = "android-public-media-parser-v8-hls-variants:" + mediaHosts.sorted().joinToString(",")
    private fun uri(value: String): URI? = runCatching { URI(value) }.getOrNull()?.takeIf {
        it.scheme == "https" && it.userInfo == null && it.port == -1 && !it.host.isNullOrEmpty()
    }
    fun source(value: String) = uri(value)?.host?.lowercase() in setOf("narto-drama.com", "edge.narto-drama.com")
    fun media(value: String): Boolean {
        val host = uri(value)?.host?.lowercase() ?: return false
        return mediaHosts.any { host == it || host.endsWith(".$it") }
    }
    fun hls(value: String): Boolean {
        val url = uri(value) ?: return false
        val host = url.host.lowercase()
        val path = url.path.orEmpty().lowercase()
        return path.contains(".m3u8") || ((host == "narto-drama.com" || host.endsWith(".narto-drama.com")) && path.startsWith("/e/m/"))
    }
    fun poster(value: String): Boolean {
        val host = uri(value)?.host?.lowercase() ?: return false
        return host != "localhost" && !host.endsWith(".local.com") && !host.matches(Regex("[0-9.:]+"))
    }
    fun resolve(value: String) = runCatching { URI(BASE).resolve(value).toString() }.getOrDefault("")
    fun subtitle(value: String) = if (value.isBlank()) "" else resolve(value).takeIf(::media).orEmpty()
    fun slug(value: String): String? {
        val url = resolve(value)
        if (!source(url)) return null
        return Regex("^/detail/watch/([a-z0-9][a-z0-9-]{0,199})(?:/[0-9]+)?/?$")
            .matchEntire(URI(url).path)?.groupValues?.get(1)
    }
    fun renewal(slug: String, number: Int): String {
        require(number in 1..5000)
        return detail(slug).substringBefore("?").removeSuffix("/1") + "/$number/refresh-source?lang=pt-PT&force=1"
    }
    fun detail(slug: String): String {
        require(slug.matches(Regex("[a-z0-9][a-z0-9-]{0,199}")))
        return "$BASE/detail/watch/$slug/1?lang=pt-PT"
    }
}
