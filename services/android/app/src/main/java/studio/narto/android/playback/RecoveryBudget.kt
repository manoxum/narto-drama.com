package studio.narto.android.playback

/** One renewal per interruption; reset only after sustained progress or a new play intent. */
class RecoveryBudget {
    private var attempts = 0
    private var interruptedAt = 0L
    var softwareFallback = false
        private set
    fun reset() { attempts = 0; softwareFallback = false }
    fun decoderFailure(): Boolean {
        if (softwareFallback) return false
        softwareFallback = true
        return true
    }
    fun progress(positionMs: Long) {
        if (attempts > 0 && positionMs >= interruptedAt + 30000) attempts = 0
    }
    fun request(positionMs: Long): Boolean {
        if (attempts >= 1) return false
        attempts++
        interruptedAt = positionMs
        return true
    }
}
