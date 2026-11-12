package studio.narto.android.playback

import studio.narto.android.model.Episode
import studio.narto.android.model.Progress

object ContinueEpisode {
    fun choose(episodes: List<Episode>, progress: Progress?): Episode? {
        val available = episodes.filter { it.canAttemptPlayback }.sortedBy { it.number }
        if (progress == null) return available.firstOrNull()
        val completed = progress.completed || (progress.duration > 0 && progress.position / progress.duration >= .95)
        if (!completed) available.firstOrNull { it.number == progress.episode }?.let { return it }
        return available.firstOrNull { it.number > progress.episode }
            ?: available.lastOrNull { it.number <= progress.episode } ?: available.firstOrNull()
    }
}
