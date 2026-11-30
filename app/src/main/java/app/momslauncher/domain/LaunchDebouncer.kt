package app.momslauncher.domain

/**
 * Ignores any tap within [windowMillis] of the last accepted one, so a double tap launches once.
 * [clock] must be monotonic (milliseconds).
 */
class LaunchDebouncer(
    private val windowMillis: Long = DEFAULT_WINDOW_MILLIS,
    private val clock: () -> Long,
) {
    private var lastAccepted: Long? = null

    /** True if this tap may act; the tap is then recorded as the latest launch. */
    @Synchronized
    fun tryAcquire(): Boolean {
        val now = clock()
        val last = lastAccepted
        if (last != null && now - last < windowMillis) return false
        lastAccepted = now
        return true
    }

    companion object {
        const val DEFAULT_WINDOW_MILLIS = 700L
    }
}
