package studio.narto.android.home

import studio.narto.android.model.*
import studio.narto.android.offline.Download
import studio.narto.android.offline.DownloadPolicy
import studio.narto.android.playback.ContinueEpisode

data class HomeItem(val series: Series, val caption: String = "", val episode: Int? = null,
    val fraction: Double? = null, val offline: Download? = null)
data class HomeShelf(val title: String, val items: List<HomeItem>, val wide: Boolean = false)

object HomeSections {
    fun build(catalog: List<Series>, progress: List<Progress>, follows: List<Follow>, downloads: List<Download>,
        episodes: Map<String, List<Episode>> = emptyMap(), now: Long = System.currentTimeMillis()): List<HomeShelf> {
        val all = catalog.distinctBy { it.slug }
        val bySlug = all.associateBy { it.slug }
        val latest = progress.sortedByDescending { it.observed }.distinctBy { it.slug }
        val shelves = mutableListOf<HomeShelf>()
        fun add(title: String, items: List<HomeItem>, wide: Boolean = false) {
            if (items.isNotEmpty()) shelves.add(HomeShelf(title, items.distinctBy { it.series.slug }.take(20), wide))
        }
        val continuing = latest.mapNotNull { value ->
            val series = bySlug[value.slug] ?: return@mapNotNull null
            val completed = value.completed || (value.duration > 0 && value.position / value.duration >= .95)
            val cached = episodes[value.slug].orEmpty()
            val target = if (cached.isNotEmpty()) ContinueEpisode.choose(cached, value)?.number
                else if (completed) (value.episode + 1).takeIf { it <= series.episodeCount } else value.episode
            if (target == null || completed && target <= value.episode) return@mapNotNull null
            HomeItem(series, "Ep. $target · ${if (completed) "Próximo episódio" else "${(value.position / 60).toInt()} min vistos"}", target,
                if (completed) 0.0 else (if (value.duration > 0) value.position / value.duration else 0.0).coerceIn(0.0, 1.0))
        }
        val ranked = all.filter { it.popularity != null }.sortedByDescending { it.popularity }
        add(if (ranked.isNotEmpty()) "Em alta" else "Em destaque", (ranked.ifEmpty { all.sortedByDescending { it.discoveredAt } }).take(8).map { HomeItem(it, it.tags.take(2).joinToString(" · ")) }, true)
        add("Continuar a assistir", continuing, true)
        fun offline(pinned: Boolean) = downloads.filter { it.pinned == pinned && it.state == "ready" && !DownloadPolicy.expired(it.pinned, it.watchedAt, now) }
            .groupBy { it.slug }.values.sortedByDescending { group -> group.maxOf { it.updated } }.mapNotNull { group ->
                val entry = group.minBy { it.episode.number }
                val series = bySlug[entry.slug] ?: return@mapNotNull null
                HomeItem(series, "${group.size} ${if (group.size == 1) "disponível" else "disponíveis"} · Ep. ${entry.episode.number}", entry.episode.number, offline = entry)
            }
        add("Guardados offline", offline(true))
        val saved = follows.filter { it.followed }.sortedByDescending { it.observed }.mapNotNull { bySlug[it.slug] }.map { HomeItem(it) }
        add("Minha lista", saved)
        add("Prontos para ver", offline(false))
        add("Vistas recentemente", latest.mapNotNull { bySlug[it.slug] }.map { HomeItem(it) })
        add("Adicionados recentemente", all.sortedByDescending { it.discoveredAt }.take(12).map { HomeItem(it) })
        add("Séries dubladas", all.filter { it.audio == "dubbed" }.take(12).map { HomeItem(it) })
        add("Em lançamento", all.filter { it.status == "ongoing" }.take(12).map { HomeItem(it) })
        add("Séries completas", all.filter { it.status == "completed" }.take(12).map { HomeItem(it) })
        val genres = all.flatMap { it.tags }.groupingBy { it }.eachCount().entries.sortedWith(compareByDescending<Map.Entry<String, Int>> { it.value }.thenBy { it.key }).take(3)
        genres.forEach { (genre, _) -> add(genre, all.filter { genre in it.tags }.take(12).map { HomeItem(it) }) }
        return shelves
    }
}
