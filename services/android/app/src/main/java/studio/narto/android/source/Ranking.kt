package studio.narto.android.source

import java.text.Normalizer
import java.util.Locale
import studio.narto.android.model.Series

object Ranking {
    private val stop = setOf("a", "as", "o", "os", "de", "da", "do", "das", "dos", "e", "em", "um", "uma", "para")
    private val marks = Regex("\\p{M}+")
    private val separators = Regex("[^\\p{L}\\p{N}]+")
    fun normalize(value: String) = Normalizer.normalize(value.lowercase(Locale.ROOT), Normalizer.Form.NFD)
        .replace(marks, "").replace(separators, " ").trim()
    private fun words(normalized: String) = normalized.split(" ").filter { it.length > 1 && it !in stop }
    private class Query(value: String) {
        val normalized = normalize(value)
        private val tokens = words(normalized)
        private val grams = HashMap<String, Set<String>>()
        private val matches = tokens.associateWith { HashMap<String, Double>() }
        private fun trigrams(value: String) = grams.getOrPut(value) { ("  $value ").windowed(3).toSet() }
        private fun similarity(a: String, b: String): Double {
            if (a == b) return 1.0
            val x = trigrams(a); val y = trigrams(b)
            return 2.0 * x.count { it in y } / (x.size + y.size).coerceAtLeast(1)
        }
        private fun coverage(text: String): Double {
            val words = words(text).distinct()
            return tokens.map { q -> words.maxOfOrNull { w ->
                matches.getValue(q).getOrPut(w) {
                    when { q == w -> 1.0; w.contains(q) && q.length >= 3 -> .85
                        else -> similarity(q, w).takeIf { it >= .35 } ?: 0.0 }
                }
            } ?: 0.0 }.average().takeIf { it.isFinite() } ?: 0.0
        }
        fun score(series: Series): Double {
            if (normalized.isEmpty()) return 0.0
            val title = normalize(series.title)
            if (normalized == title) return 1.0
            if (tokens.isEmpty()) return 0.0
            val titleScore = coverage(title)
            val synopsisScore = coverage(normalize(series.synopsis))
            if (titleScore == 0.0 && synopsisScore == 0.0) return 0.0
            return (.7 * titleScore + .2 * synopsisScore + .1 * similarity(normalized, title)).coerceAtMost(.99)
        }
    }
    fun score(query: String, series: Series): Double = Query(query).score(series)
    fun rank(query: String, items: List<Series>): List<Series> {
        if (query.isBlank()) return items
        val scorer = Query(query)
        return items.map {
            if (Thread.currentThread().isInterrupted) throw InterruptedException()
            it to scorer.score(it)
        }.filter { it.second > 0 }.sortedWith(compareByDescending<Pair<Series, Double>> { it.second }.thenBy { it.first.title })
            .map { it.first }
    }
}
