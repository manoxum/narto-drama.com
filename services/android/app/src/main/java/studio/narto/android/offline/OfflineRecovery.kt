package studio.narto.android.offline

import android.content.Context
import android.os.Handler
import android.os.Looper
import studio.narto.android.model.Episode

class OfflineRecovery(context: Context, slug: String, episode: Episode, recover: () -> Unit,
    watch: (() -> Unit) -> (() -> Unit) = { lost -> NetworkLoss.watch(context, lost) }) {
    private val store = OfflineStore(context)
    private val handler = Handler(Looper.getMainLooper())
    private var released = false
    private var switched = false
    private val local = store.ready(slug, episode.number)?.let { it.media == episode.media && it.cachedStreams == episode.cachedStreams } == true
    private val unwatch = watch { handler.post {
            if (!released && !switched && !local && store.ready(slug, episode.number) != null) {
                switched = true; recover()
            }
        } }
    fun release() { if (!released) { released = true; unwatch(); handler.removeCallbacksAndMessages(null) } }
}
