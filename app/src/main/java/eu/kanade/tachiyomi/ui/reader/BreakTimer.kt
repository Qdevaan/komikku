package eu.kanade.tachiyomi.ui.reader

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Counts how long someone has been reading without a break.
 */
class BreakTimer {

    private var readingTime = Duration.ZERO
    private var lastSeen: Duration? = null

    /**
     * To be called every [INTERVAL] while the reader is open.
     *
     * @param now any clock that also runs while the device sleeps.
     * @return the time read since the last break. Being away for [BREAK] counts as one.
     */
    fun onReading(now: Duration): Duration {
        val away = lastSeen?.let { now - it }
        lastSeen = now
        when {
            away == null || away < Duration.ZERO || away >= BREAK -> readingTime = Duration.ZERO
            away <= INTERVAL * 2 -> readingTime += away
        }
        return readingTime
    }

    fun restart() {
        readingTime = Duration.ZERO
    }

    companion object {
        val INTERVAL = 15.seconds
        val BREAK = 5.minutes

        /** Shared, so that opening another title doesn't count as a break. */
        val shared = BreakTimer()
    }
}
