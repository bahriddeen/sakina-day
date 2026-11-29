package uz.sakina.alarm.task

import com.google.common.truth.Truth.assertThat
import kotlin.random.Random
import org.junit.Test
import uz.sakina.alarm.task.MemoryBoard.Tap

class MemoryBoardTest {
    @Test fun threeFiveOrSevenTilesLight() {
        assertThat((3..5).map { MemoryBoard(it, 1, Random(1)).lit.size }).containsExactly(3, 5, 7).inOrder()
        for (size in 3..5) assertThat(MemoryBoard(size, 1, Random(1)).lit.all { it in 0 until size * size }).isTrue()
    }

    @Test fun findingThemAllEndsTheRoundAndTheLastRoundTheTask() {
        val b = MemoryBoard(3, 2, Random(1))
        val first = b.lit.toList()
        assertThat(b.tap(first[0])).isEqualTo(Tap.RIGHT)
        assertThat(b.found).containsExactly(first[0])
        assertThat(b.tap(first[1])).isEqualTo(Tap.RIGHT)
        assertThat(b.tap(first[2])).isEqualTo(Tap.ROUND_DONE)
        assertThat(b.round).isEqualTo(2)
        assertThat(b.found).isEmpty()
        val second = b.lit.toList()
        second.dropLast(1).forEach { assertThat(b.tap(it)).isEqualTo(Tap.RIGHT) }
        assertThat(b.tap(second.last())).isEqualTo(Tap.DONE)
    }

    @Test fun aMistakeShowsANewPatternInTheSameRound() {
        val b = MemoryBoard(5, 3, Random(1))
        val before = b.lit
        b.tap(before.first())
        assertThat(b.tap((0 until 25).first { it !in before })).isEqualTo(Tap.WRONG)
        assertThat(b.round).isEqualTo(1)
        assertThat(b.found).isEmpty()
        assertThat(b.lit).isNotEqualTo(before)
    }

    @Test fun theNewPatternIsNeverTheOneJustShown() {
        val b = MemoryBoard(3, 1, Random(9))
        repeat(2_000) {
            val before = b.lit
            b.tap((0 until 9).first { it !in before })
            assertThat(b.lit).isNotEqualTo(before)
        }
    }

    @Test fun tappingAFoundTileAgainIsNotAMistake() {
        val b = MemoryBoard(4, 1, Random(1))
        val tile = b.lit.first()
        b.tap(tile)
        assertThat(b.tap(tile)).isEqualTo(Tap.RIGHT)
        assertThat(b.found).containsExactly(tile)
    }
}
