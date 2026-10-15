package studio.narto.android.offline

import android.content.Context
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import studio.narto.android.playback.MediaClient
import java.io.File

@androidx.media3.common.util.UnstableApi
object MediaStorage {
    private var cache: SimpleCache? = null
    @Volatile private var active = ""
    @Synchronized fun cache(context: Context): SimpleCache = cache ?: SimpleCache(
        File(context.applicationContext.filesDir, "offline-media"), ProtectedEvictor(DownloadPolicy.CACHE_BYTES, { key ->
            key.startsWith(active.ifEmpty { "\u0000" }) || OfflineStore(context).protected(key)
        }, { key -> OfflineStore(context).expired(key) }),
        StandaloneDatabaseProvider(context.applicationContext)).also { cache = it }
    fun prefix(slug: String, number: Int) = "$slug:$number|"
    fun factory(context: Context, slug: String, number: Int, network: Boolean = true, playback: Boolean = false): CacheDataSource.Factory {
        val prefix = prefix(slug, number)
        if (playback) active = prefix
        return CacheDataSource.Factory().setCache(cache(context))
            .setFlags(if (playback) CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR else 0)
            .setCacheKeyFactory { spec -> prefix + spec.uri.toString() }
            .setUpstreamDataSourceFactory(if (network) OkHttpDataSource.Factory(MediaClient.create()) else null)
    }
    fun deactivate(slug: String, number: Int) { if (active == prefix(slug, number)) active = "" }
    fun isActive(slug: String, number: Int) = active == prefix(slug, number)
    fun remove(context: Context, slug: String, number: Int) {
        val cache = cache(context); val prefix = prefix(slug, number)
        cache.keys.filter { it.startsWith(prefix) }.forEach(cache::removeResource)
    }
}
