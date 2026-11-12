package studio.narto.android.detail

import studio.narto.android.model.Episode
import studio.narto.android.offline.Download
import studio.narto.android.offline.DownloadPolicy

data class EpisodeAvailability(val enabled: Boolean, val offline: Boolean, val pinned: Boolean, val description: String) {
    companion object {
        fun read(episode: Episode, entry: Download?, now: Long): EpisodeAvailability {
            val expired = entry != null && DownloadPolicy.expired(entry.pinned, entry.watchedAt, now)
            val ready = entry?.state == "ready" && !expired
            val state = when (entry?.state) {
                "ready" -> if (expired) "Pré-carregamento expirado" else if (entry.pinned) "Guardado offline" else "Pré-carregado para offline"
                "downloading" -> "Download em curso"
                "queued" -> "Download na fila"
                "paused" -> "Pré-carregamento pausado"
                "failed" -> "Download falhou"
                "expired" -> "Pré-carregamento removido"
                else -> ""
            }
            return EpisodeAvailability(episode.canAttemptPlayback || ready, ready, entry?.pinned == true, "Episódio ${episode.number}${if (state.isEmpty()) "" else " · $state"}")
        }
    }
}
