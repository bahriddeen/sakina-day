package uz.sakina.alarm.task

import kotlin.random.Random

/** The memory task: tiles light up, go dark, and have to be tapped from memory. */
class MemoryBoard(val size: Int, val rounds: Int, private val random: Random = Random.Default) {
    enum class Tap { RIGHT, WRONG, ROUND_DONE, DONE }

    /** The tiles to find, counted row by row. */
    var lit: Set<Int> = emptySet()
        private set
    var found: Set<Int> = emptySet()
        private set
    var round = 1
        private set

    init { deal() }

    fun tap(tile: Int): Tap {
        if (tile !in lit) {
            deal()
            return Tap.WRONG
        }
        found = found + tile
        if (found.size < lit.size) return Tap.RIGHT
        if (round == rounds) return Tap.DONE
        round++
        deal()
        return Tap.ROUND_DONE
    }

    /** A new pattern, never the one just shown. */
    private fun deal() {
        val before = lit
        do lit = (0 until size * size).shuffled(random).take(COUNT.getValue(size)).toSet() while (lit == before)
        found = emptySet()
    }

    private companion object {
        val COUNT = mapOf(3 to 3, 4 to 5, 5 to 7)
    }
}
