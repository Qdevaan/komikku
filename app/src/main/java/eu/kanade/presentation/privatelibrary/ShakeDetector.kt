package eu.kanade.presentation.privatelibrary

import kotlin.math.sqrt

/**
 * Detects a deliberate shake: a few strong jolts right after each other, so a bump or a step doesn't count.
 */
class ShakeDetector {
    private var jolts = 0
    private var lastJoltMillis = 0L

    /**
     * @param x Acceleration in m/s², gravity included, as are [y] and [z].
     * @return True once for every shake.
     */
    fun onAcceleration(x: Float, y: Float, z: Float, timeMillis: Long): Boolean {
        if (sqrt(x * x + y * y + z * z) < JOLT_ACCELERATION) return false

        val sinceLastJolt = timeMillis - lastJoltMillis
        // Still the same jolt
        if (jolts > 0 && sinceLastJolt < MIN_JOLT_GAP_MILLIS) return false

        jolts = if (sinceLastJolt > MAX_JOLT_GAP_MILLIS) 1 else jolts + 1
        lastJoltMillis = timeMillis
        if (jolts < JOLTS_PER_SHAKE) return false
        jolts = 0
        return true
    }

    companion object {
        /** 2.2 times the gravity. */
        private const val JOLT_ACCELERATION = 21.6f
        private const val MIN_JOLT_GAP_MILLIS = 80L
        private const val MAX_JOLT_GAP_MILLIS = 500L
        private const val JOLTS_PER_SHAKE = 3
    }
}
