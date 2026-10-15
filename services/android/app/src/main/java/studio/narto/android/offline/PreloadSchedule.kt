package studio.narto.android.offline

/** Revisit incomplete windows without replacing WorkManager's active jobs. */
class PreloadSchedule {
    private var last: Long? = null
    fun reset() { last = null }
    fun prepare(enabled: Boolean, wifi: Boolean, states: List<String?>, now: Long): Boolean {
        if (!enabled || !wifi) { reset(); return false }
        val previous = last
        if (previous != null && (now - previous < RETRY_MS || states.none { it in retryable })) return false
        last = now
        return true
    }
    companion object {
        const val RETRY_MS = 60000L
        private val retryable = setOf(null, "failed", "paused", "expired")
    }
}
