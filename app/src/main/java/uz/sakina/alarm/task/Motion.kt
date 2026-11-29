package uz.sakina.alarm.task

import kotlin.math.abs
import kotlin.math.sqrt
import uz.sakina.alarm.ShakeStrength

private const val GRAVITY = 9.81f

private fun magnitude(x: Float, y: Float, z: Float): Float = sqrt(x * x + y * y + z * z)

/** Counts shakes from the motion sensor's samples (m/s², gravity included). A shake is one sharp swing. */
class ShakeDetector(strength: ShakeStrength) {
    private val threshold = when (strength) {
        ShakeStrength.GENTLE -> 7f
        ShakeStrength.NORMAL -> 13f
        ShakeStrength.STRONG -> 20f
    }
    private var ready = true
    private var lastAt = Long.MIN_VALUE / 2

    /** True when this sample completes a shake. */
    fun onSample(x: Float, y: Float, z: Float, atMs: Long): Boolean {
        val force = abs(magnitude(x, y, z) - GRAVITY)
        // It has to calm down between swings, so one long push isn't many.
        if (force < threshold * 0.5f) ready = true
        if (!ready || force < threshold || atMs - lastAt < MIN_GAP_MS) return false
        ready = false
        lastAt = atMs
        return true
    }

    private companion object {
        const val MIN_GAP_MS = 150L
    }
}

/**
 * Counts steps from the motion sensor, so no permission is needed and every phone can do it. A step is a soft bump in
 * the smoothed force; only bumps in a walking rhythm count, so a jolt or shaking the phone in bed doesn't.
 */
class StepDetector {
    private var smooth = GRAVITY
    private var level = GRAVITY
    private var peak = 0f
    private var above = false
    private var lastAt = Long.MIN_VALUE / 2
    private var run = 0

    /** Steps this sample adds: 0, 1, or several once the first few show a rhythm. */
    fun onSample(x: Float, y: Float, z: Float, atMs: Long): Int {
        val m = magnitude(x, y, z)
        smooth += (m - smooth) * SMOOTH
        level += (smooth - level) * LEVEL
        val bump = smooth - level
        if (bump > UP) {
            above = true
            peak = maxOf(peak, bump)
            return 0
        }
        if (!above || bump > DOWN) return 0
        // The bump is over.
        above = false
        val tooHard = peak > HARDEST
        peak = 0f
        val gap = atMs - lastAt
        lastAt = atMs
        if (tooHard || gap < MIN_GAP_MS) {
            run = 0
            return 0
        }
        run = if (gap > MAX_GAP_MS) 1 else run + 1
        return when {
            run < RHYTHM -> 0
            run == RHYTHM -> RHYTHM
            else -> 1
        }
    }

    private companion object {
        const val SMOOTH = 0.35f
        const val LEVEL = 0.02f
        const val UP = 0.55f
        const val DOWN = 0.1f
        const val HARDEST = 9f
        const val MIN_GAP_MS = 260L
        const val MAX_GAP_MS = 1_500L
        const val RHYTHM = 4
    }
}
