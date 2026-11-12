package studio.narto.android.source

import android.content.Context
import java.net.URLEncoder
import studio.narto.android.model.Detail
import studio.narto.android.storage.LocalDatabase
import studio.narto.android.storage.EpisodeStore

class CatalogRepository(context: Context, private val local: LocalDatabase, private val episodes: EpisodeStore, cacheName: String = "source-cache",
    private val fetchDetail: ((String) -> String)? = null) : CatalogDiscovery, AutoCloseable {
    private val http = SourceHttp()
    private val searchHttp = SourceHttp(timeoutSeconds = 12, maxAttempts = 1)
    override fun cancelSearch() = searchHttp.cancel()
    override fun close() { http.close(); searchHttp.close() }
    private val cache = context.getSharedPreferences(cacheName, Context.MODE_PRIVATE)
    init {
        if (cache.getInt("metadata-version", 0) < 1) {
            cache.edit().apply { cache.all.keys.filter { it.startsWith("detail:") }.forEach { remove(it) } }
                .putInt("metadata-version", 1).apply()
        }
        val policy = Policy.mediaCacheKey
        if (cache.getString("media-policy", "") != policy) {
            local.writableDatabase.execSQL("UPDATE episodes SET expires=0")
            cache.edit().apply { cache.all.keys.filter { it.startsWith("detail:") }.forEach { remove(it) } }
                .putString("media-policy", policy).apply()
        }
    }
    fun loadMore(): CatalogPage {
        val cursor = cache.getString("cursor", "${Policy.BASE}/?lang=pt-PT&page=1")!!
        val page = CatalogParser.page(http.get(cursor))
        local.save(page.items)
        cache.edit().putString("cursor", page.next ?: "${Policy.BASE}/?lang=pt-PT&page=1")
            .putLong("catalog-checked", System.currentTimeMillis()).apply()
        return page
    }
    fun catalogDue() = local.catalog().isEmpty() || cache.getLong("catalog-checked", 0) < System.currentTimeMillis() - 30 * 60 * 1000
    fun subtitle(slug: String, number: Int): String {
        val key = "subtitle-empty:$slug:$number"
        if (cache.getLong(key, 0) > System.currentTimeMillis()) return ""
        val request = SourceHttp(timeoutSeconds = 6, maxAttempts = 1)
        return try {
            DetailParser.renewed(request.get(Policy.renewal(slug,number),true),number).subtitle.also {
                if (it.isEmpty()) cache.edit().putLong(key,System.currentTimeMillis()+2*60*1000).apply()
            }
        } finally { request.close() }
    }
    override fun search(query: String): Boolean {
        if (query.trim().length < 3) return false
        val key = "search:" + Ranking.normalize(query)
        if (cache.getLong(key, 0) > System.currentTimeMillis()) return false
        try {
            val page = CatalogParser.search(searchHttp.get("${Policy.BASE}/search?q=${URLEncoder.encode(query, "UTF-8")}&limit=50&lang=pt-PT", true))
            local.save(page.items)
            cache.edit().putLong(key, System.currentTimeMillis() + (if (page.partial) 2 else 15) * 60 * 1000).apply()
            return page.partial
        } catch (e: Exception) {
            if (e is InterruptedException || Thread.currentThread().isInterrupted) throw e
            cache.edit().putLong(key, System.currentTimeMillis() + 2 * 60 * 1000).apply()
            throw e
        }
    }
    fun detail(slug: String, force: Boolean = false): Detail {
        val cached = episodes.detail(slug)
        if (!force && cached != null && cache.getLong("detail:$slug", 0) > System.currentTimeMillis() - 6 * 60 * 60 * 1000) return cached
        val series = local.series(slug) ?: throw SourceFailure("Série não encontrada")
        return try {
            val url = Policy.detail(slug)
            val detail = DetailParser.parse(fetchDetail?.invoke(url) ?: http.get(url), series)
            episodes.save(detail)
            cache.edit().putLong("detail:$slug", System.currentTimeMillis()).apply()
            detail
        } catch (e: Exception) {
            if (force || e is InterruptedException || Thread.currentThread().isInterrupted || cached == null) throw e
            cached
        }
    }
    fun playback(slug: String, number: Int, force: Boolean = false): Detail {
        val cached = episodes.detail(slug) ?: detail(slug)
        val current = cached.copy(episodes = cached.episodes.map { it.copy(hls = it.hls || Policy.hls(it.media)) })
        val old = current.episodes.firstOrNull { it.number == number } ?: throw SourceFailure("Episódio não encontrado")
        if (!force) episodes.freshEpisode(slug, number)?.let { fresh ->
            return current.copy(episodes = current.episodes.map { if (it.number == number) fresh else it })
        }
        val fresh = try { DetailParser.renewed(http.get(Policy.renewal(slug, number), true), number) }
        catch (e: Exception) {
            if (e is InterruptedException || Thread.currentThread().isInterrupted) throw e
            if (!force && old.playable && !old.media.contains("/e/p/")) return current
            throw SourceFailure("Não foi possível renovar este episódio na fonte. Tenta novamente.")
        }
        if (!fresh.playable) throw SourceFailure("O formato deste vídeo ainda não é compatível.")
        episodes.ensure(slug, fresh, System.currentTimeMillis() + 20 * 60 * 1000, true)
        return current.copy(episodes = current.episodes.map { if (it.number == number) fresh else it })
    }
}
