package xyz.devvydont.smprpg

import xyz.devvydont.smprpg.enchantments.table.TableBonuses
import kotlin.random.Random
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class TableBonusesTest {

    /** Gives the listed rolls in order. */
    private class FixedRolls(vararg rolls: Double) : Random() {
        private val remaining = rolls.toMutableList()
        override fun nextBits(bitCount: Int): Int = error("Only nextDouble is expected here.")
        override fun nextDouble(): Double = remaining.removeFirst()
    }

    @Test
    fun `a table without runes changes nothing`() {
        val bonuses = TableBonuses()
        assertEquals(50, bonuses.requiredLevel(50))
        assertEquals(32, bonuses.reagentAmount(32))
        assertEquals(0, bonuses.magicProficiency)
        assertFalse(bonuses.rollExtraLevel(FixedRolls(0.0)))
        assertFalse(bonuses.rollKeepScroll(FixedRolls(0.0)))
    }

    @Test
    fun `a full set of runes counts as ten`() {
        assertEquals(40, TableBonuses(ambition = 10).requiredLevel(50))
        assertEquals(85, TableBonuses(greed = 10).reagentAmount(100))
        assertEquals(100, TableBonuses(potential = 10, insight = 10).magicProficiency)
    }

    @Test
    fun `discounts never make a reagent free`() {
        assertEquals(1, TableBonuses(greed = 10).reagentAmount(1))
    }

    @Test
    fun `required levels round down`() {
        assertEquals(9, TableBonuses(ambition = 1).requiredLevel(10))
    }

    @Test
    fun `blessings need four runes of divinity`() {
        assertFalse(TableBonuses(divinity = 3).allowsBlessings)
        assertTrue(TableBonuses(divinity = 4).allowsBlessings)
    }

    @Test
    fun `an extra level and keeping the scroll are rolled separately`() {
        val bonuses = TableBonuses(fortuity = 2, memorization = 2)
        val rolls = FixedRolls(0.004, 0.9)
        assertTrue(bonuses.rollExtraLevel(rolls))
        assertFalse(bonuses.rollKeepScroll(rolls))
    }
}
