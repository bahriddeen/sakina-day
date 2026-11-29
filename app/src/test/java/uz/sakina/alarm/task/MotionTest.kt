package uz.sakina.alarm.task

import com.google.common.truth.Truth.assertThat
import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.sin
import kotlin.random.Random
import org.junit.Test
import uz.sakina.alarm.ShakeStrength

/** Accelerometer traces at 50 samples a second, gravity included, as phones report them. */
class MotionTest {
    private val g = 9.81f

    private fun shakes(strength: ShakeStrength, seconds: Double, sample: (Double) -> Triple<Float, Float, Float>): Int {
        val d = ShakeDetector(strength)
        return (0 until (seconds * 50).toInt()).count { i -> sample(i / 50.0).let { (x, y, z) -> d.onSample(x, y, z, i * 20L) } }
    }

    /** [perSecond] swings of [peak] m/s² from side to side, the phone upright. */
    private fun swings(perSecond: Double, peak: Double) = { t: Double -> Triple((peak * sin(PI * perSecond * t)).toFloat(), g, 0f) }

    private fun steps(seconds: Double, sample: (Double) -> Float): Int {
        val d = StepDetector()
        return (0 until (seconds * 50).toInt()).sumOf { i -> d.onSample(0f, 0f, sample(i / 50.0), i * 20L) }
    }

    /** A step is a bump of [peak] m/s² above gravity, a tenth of a second wide. */
    private fun walk(perSecond: Double, peak: Double, noise: Double = 0.3) = Random(5).let { r ->
        { t: Double ->
            val phase = (t * perSecond) % 1.0
            val bump = exp(-((phase - 0.5) / perSecond).let { it * it } * perSecond * perSecond / 0.02)
            (g + peak * bump - peak * 0.25 + (r.nextDouble() - 0.5) * noise).toFloat()
        }
    }

    // --- Shaking ----------------------------------------------------------------------------------------------

    @Test fun aStillPhoneIsNotShaken() {
        for (s in ShakeStrength.entries) assertThat(shakes(s, 20.0) { Triple(0.05f, g, 0.1f) }).isEqualTo(0)
    }

    @Test fun turningItSlowlyIsNotShaking() {
        val n = shakes(ShakeStrength.GENTLE, 10.0) { t -> Triple((g * sin(t)).toFloat(), (g * kotlin.math.cos(t)).toFloat(), 0f) }
        assertThat(n).isEqualTo(0)
    }

    @Test fun everySharpSwingCounts() {
        // Four swings a second for ten seconds, 30 m/s² each.
        assertThat(shakes(ShakeStrength.NORMAL, 10.0, swings(4.0, 30.0))).isIn(38..41)
    }

    @Test fun strongerSettingsNeedStrongerShaking() {
        fun all(peak: Double) = ShakeStrength.entries.map { shakes(it, 10.0, swings(4.0, peak)) > 30 }
        assertThat(all(12.0)).containsExactly(false, false, false).inOrder()
        assertThat(all(17.0)).containsExactly(true, false, false).inOrder()
        assertThat(all(23.0)).containsExactly(true, true, false).inOrder()
        assertThat(all(34.0)).containsExactly(true, true, true).inOrder()
    }

    /** One long push (a car braking, the phone thrown) is one shake, however long it lasts. */
    @Test fun aLongPushIsOneShake() {
        val n = shakes(ShakeStrength.NORMAL, 4.0) { t -> Triple(if (t in 1.0..3.0) 30f else 0f, g, 0f) }
        assertThat(n).isEqualTo(1)
    }

    @Test fun aRattleIsNotManyShakes() {
        // 20 swings a second can't be a hand; at most one shake each 150 ms is counted.
        assertThat(shakes(ShakeStrength.NORMAL, 3.0, swings(20.0, 40.0))).isAtMost(20)
    }

    // --- Walking ----------------------------------------------------------------------------------------------

    @Test fun walkingCountsTheSteps() {
        assertThat(steps(10.0, walk(2.0, 5.0))).isIn(18..22)
    }

    @Test fun slowAndBriskWalkingCountToo() {
        assertThat(steps(20.0, walk(1.2, 4.0))).isIn(21..26)
        assertThat(steps(10.0, walk(2.6, 7.0))).isIn(23..28)
    }

    /** The complaint about Alarmy's steps: "you have to stomp". A soft step in socks must count. */
    @Test fun softStepsCount() {
        assertThat(steps(10.0, walk(1.8, 2.6, noise = 0.2))).isIn(15..20)
    }

    @Test fun aStillPhoneTakesNoSteps() {
        val r = Random(2)
        assertThat(steps(60.0) { (g + (r.nextDouble() - 0.5) * 0.6).toFloat() }).isEqualTo(0)
    }

    @Test fun oneJoltIsNotAStep() {
        assertThat(steps(5.0) { t -> if (t in 2.0..2.1) g + 8f else g }).isEqualTo(0)
    }

    @Test fun shakingItInBedIsNotWalking() {
        assertThat(steps(10.0) { t -> (g + 25 * sin(2 * PI * 4 * t)).toFloat() }).isEqualTo(0)
    }

    @Test fun walkingIsCountedWhicheverWayThePhoneIsHeld() {
        val d = StepDetector()
        val w = walk(2.0, 5.0)
        val n = (0 until 500).sumOf { i -> val a = w(i / 50.0); d.onSample(a * 0.6f, a * 0.64f, a * 0.48f, i * 20L) }
        assertThat(n).isIn(18..22)
    }
}
