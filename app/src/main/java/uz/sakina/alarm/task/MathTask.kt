package uz.sakina.alarm.task

import kotlin.random.Random
import uz.sakina.alarm.MathLevel

data class MathProblem(val text: String, val answer: Int)

/** Sums for the math task: 14 + 8 (easy), 7 × 8 + 13 (medium), 23 × 7 − 38 (hard). Answers are never negative. */
object MathProblems {
    /** A new problem, never the same as [last]. */
    fun next(level: MathLevel, random: Random = Random.Default, last: MathProblem? = null): MathProblem =
        generateSequence { make(level, random) }.first { it != last }

    private fun make(level: MathLevel, random: Random): MathProblem {
        val (text, value) = when (level) {
            MathLevel.EASY -> random.nextInt(11, 90).let { "$it" to it }
            MathLevel.MEDIUM -> product(random.nextInt(3, 10), random.nextInt(3, 10))
            MathLevel.HARD -> product(random.nextInt(12, 50), random.nextInt(3, 10))
        }
        val other = if (level == MathLevel.EASY) random.nextInt(2, 10) else random.nextInt(11, 100)
        val minus = value >= other && random.nextBoolean()
        return MathProblem("$text ${if (minus) "−" else "+"} $other", if (minus) value - other else value + other)
    }

    private fun product(a: Int, b: Int) = "$a × $b" to a * b
}
