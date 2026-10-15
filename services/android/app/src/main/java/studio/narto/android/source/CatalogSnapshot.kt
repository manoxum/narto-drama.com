package studio.narto.android.source

import studio.narto.android.model.Series
import studio.narto.android.browse.CatalogFilters
import studio.narto.android.browse.CatalogFacets
import studio.narto.android.storage.HistoryStore
import studio.narto.android.storage.LocalDatabase
import studio.narto.android.storage.EpisodeStore
import studio.narto.android.offline.Download
import studio.narto.android.home.HomeShelf
import studio.narto.android.home.HomeSections

data class CatalogSnapshot(val items: List<Series>, val total: Int, val cached: Int,
    val canLoad: Boolean, val resume: Map<String, String>, val facets: CatalogFacets, val home: List<HomeShelf>? = null) {
    companion object {
        fun read(local: LocalDatabase, history: HistoryStore, view: String, query: String, count: Int, filters: CatalogFilters = CatalogFilters(), downloads: List<Download> = emptyList()): CatalogSnapshot {
            val progress = history.progress()
            val all = local.catalog()
            val items = when (view) {
                "list" -> {
                    val followed = history.follows().filter { it.followed }.map { it.slug }.toSet()
                    all.filter { it.slug in followed }
                }
                "history" -> {
                    val bySlug = all.associateBy { it.slug }
                    progress.map { it.slug }.distinct().mapNotNull(bySlug::get)
                }
                else -> all
            }
            val ranked = filters.apply(Ranking.rank(query, items.filter(filters::accepts)))
            val resume = progress.distinctBy { it.slug }.associate { it.slug to "Episódio ${it.episode} · ${it.position.toInt()}s" }
            val home = if (view == "discover" && query.isBlank() && filters.count == 0 && filters.sort.isEmpty() && count == 24)
                HomeSections.build(all, progress, history.follows(), downloads,
                    progress.sortedByDescending { it.observed }.distinctBy { it.slug }.take(20).associate { it.slug to EpisodeStore(local).detail(it.slug)?.episodes.orEmpty() }) else null
            return CatalogSnapshot(ranked.take(count), ranked.size, all.size,
                ranked.size > count || (view in listOf("discover", "explore") && query.isBlank()), resume, CatalogFacets.from(all), home)
        }
    }
}
