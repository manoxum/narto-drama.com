package studio.narto.android.offline

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheWriter
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import studio.narto.android.model.Detail
import studio.narto.android.model.Episode
import studio.narto.android.playback.MediaClient
import studio.narto.android.source.CatalogRepository
import java.util.concurrent.TimeUnit

/** Retain the exact cached video while adding a missing caption when online. */
@androidx.media3.common.util.UnstableApi
object SavedPlayback {
    fun resolve(context: Context, detail: Detail, number: Int, source: CatalogRepository, force: Boolean): Detail {
        val store = OfflineStore(context)
        val saved = store.ready(detail.series.slug, number) ?: return source.playback(detail.series.slug,number,force)
        var episode = saved
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        val online = manager.getNetworkCapabilities(manager.activeNetwork)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) == true
        if (saved.subtitle.isBlank() && online) {
            val old = store.find(detail.series.slug,number)
            val client = MediaClient.create().newBuilder().callTimeout(6,TimeUnit.SECONDS).build()
            val factory = MediaStorage.factory(context,detail.series.slug,number).setUpstreamDataSourceFactory(OkHttpDataSource.Factory(client))
            if (old != null) episode=repair(context,old,store,factory) {source.subtitle(detail.series.slug,number)}
        }
        return detail.copy(episodes=detail.episodes.map { if (it.number==number) episode else it })
    }
    fun repair(context: Context, old: Download, store: OfflineStore, factory: CacheDataSource.Factory, fetch: () -> String): Episode {
        val saved=old.episode
        if (saved.subtitle.isNotBlank()) return saved
        var episode=saved
            var address = ""
            try {
                address = fetch()
                if (address.isNotBlank()) {
                    var bytes = 0L
                    CacheWriter(factory.createDataSource(),DataSpec.Builder().setUri(address).build(),null) { _,cached,_ ->
                        check(cached <= 2*1024*1024) { "Subtitle exceeds limit" }; bytes=cached
                    }.cache()
                    if (store.find(old.slug,saved.number) != null) {
                        episode=saved.copy(subtitle=address)
                        store.save(old.slug,episode,old.pinned,old.state,old.bytes+bytes,existingOnly=true)
                    }
                }
            } catch (e: Exception) {
                if (address.isNotEmpty()) MediaStorage.cache(context).removeResource(MediaStorage.prefix(old.slug,saved.number)+address)
                if (e is InterruptedException || Thread.currentThread().isInterrupted) throw e
            }
        return episode
    }
}
