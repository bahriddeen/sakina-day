package uz.sakina.alarm.task

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import kotlin.random.Random
import org.junit.Test
import uz.sakina.alarm.MathLevel

class MathProblemsTest {
    /** Works the sum out on its own: × first, then + and − from the left. */
    private fun solve(text: String): Int {
        val parts = text.split(' ')
        val nums = mutableListOf(parts[0].toInt())
        val ops = mutableListOf<String>()
        for (i in 1 until parts.size step 2) {
            val n = parts[i + 1].toInt()
            if (parts[i] == "×") nums[nums.lastIndex] = nums.last() * n else { ops += parts[i]; nums += n }
        }
        return ops.foldIndexed(nums[0]) { i, sum, op -> if (op == "+") sum + nums[i + 1] else sum - nums[i + 1] }
    }

    @Test fun answersAreRightAndNeverNegative() {
        for (level in MathLevel.entries) {
            val random = Random(7)
            repeat(1_000) {
                val p = MathProblems.next(level, random)
                assertWithMessage(p.text).that(p.answer).isEqualTo(solve(p.text))
                assertWithMessage(p.text).that(p.answer).isAtLeast(0)
            }
        }
    }

    @Test fun eachLevelHasItsShape() {
        val shapes = mapOf(
            MathLevel.EASY to Regex("""\d{2} [+−] \d"""),
            MathLevel.MEDIUM to Regex("""\d × \d [+−] \d{2}"""),
            MathLevel.HARD to Regex("""\d{2} × \d [+−] \d{2}"""),
        )
        for ((level, shape) in shapes) {
            val random = Random(11)
            repeat(1_000) { assertThat(MathProblems.next(level, random).text).matches(shape.pattern) }
        }
    }

    @Test fun theSameProblemDoesNotComeTwiceInARow() {
        for (level in MathLevel.entries) {
            val random = Random(3)
            var last: MathProblem? = null
            repeat(1_000) {
                val p = MathProblems.next(level, random, last)
                assertThat(p).isNotEqualTo(last)
                last = p
            }
        }
    }
}
