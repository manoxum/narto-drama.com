package studio.narto.android.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import studio.narto.android.model.Episode

object DownloadPolicy {
    const val MAX_BYTES = 200L * 1024 * 1024
    const val CACHE_BYTES = 2L * 1024 * 1024 * 1024
    const val WATCHED_RETENTION_MS = 48L * 60 * 60 * 1000
    fun expired(pinned: Boolean, watchedAt: Long, now: Long) = !pinned && watchedAt > 0 && now - watchedAt >= WATCHED_RETENTION_MS
    fun wifi(context: Context): Boolean {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val capabilities = manager.getNetworkCapabilities(manager.activeNetwork) ?: return false
        return capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) && capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }
    fun next(episodes: List<Episode>, number: Int) = episodes.filter { it.number > number && it.playable }.sortedBy { it.number }.take(5)
}
