package xyz.devvydont.smprpg

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import xyz.devvydont.smprpg.damage.DamageCalculation
import xyz.devvydont.smprpg.damage.DamageFormulas
import xyz.devvydont.smprpg.damage.DamageStage

/** How the parts of a hit combine, and the formulas behind them. */
class DamageTest {

    @Test
    fun `flat damage is added before bonuses, and stages multiply`() {
        val hit = DamageCalculation(100.0)
        hit.multiply(DamageStage.CRITICAL, 2.0)
        hit.addBonus(0.5)
        hit.addBonus(-0.25)
        hit.addFlat(20.0)
        hit.multiply(DamageStage.DEFENSE, 0.5)
        hit.multiply(DamageStage.DEFENSE, 0.5)

        assertEquals(0.25, hit.multiplier(DamageStage.DEFENSE))
        assertEquals(1.0, hit.multiplier(DamageStage.ENCHANTMENTS))
        assertEquals((100 + 20) * 1.25 * 2 * 0.25, hit.total)
    }

    @Test
    fun `the base can change after modifiers were added`() {
        val hit = DamageCalculation(1.0)
        hit.multiply(DamageStage.STRENGTH, 3.0)
        hit.base = 10.0
        assertEquals(30.0, hit.total)
    }

    @Test
    fun `fixed damage only changes with difficulty`() {
        val hit = DamageCalculation(1.0)
        hit.multiply(DamageStage.DEFENSE, 0.1)
        hit.addFlat(50.0)
        hit.fix(500.0)
        hit.multiply(DamageStage.CRITICAL, 10.0)
        hit.multiply(DamageStage.DIFFICULTY, 2.0)
        assertEquals(1000.0, hit.total)
    }

    @Test
    fun `the boss cap counts critical hits and defense, whenever they are added`() {
        val hit = DamageCalculation(200.0)
        hit.capSoftly(100.0)
        hit.multiply(DamageStage.CRITICAL, 2.0)
        hit.multiply(DamageStage.DEFENSE, 0.5)
        assertEquals(110.0, hit.total)
    }

    @Test
    fun `limits come last and the lowest one counts`() {
        val hit = DamageCalculation(1_000.0)
        hit.limitTo(50.0)
        hit.limitTo(80.0)
        hit.multiply(DamageStage.CRITICAL, 2.0)
        assertEquals(50.0, hit.total)
    }

    @Test
    fun `damage is never negative`() {
        val hit = DamageCalculation(10.0)
        hit.addFlat(-50.0)
        assertEquals(0.0, hit.total)
    }

    @Test
    fun `a soft cap never raises damage, and stronger hits still deal more`() {
        var previous = 0.0
        for (tenths in 1..5_000) {
            val damage = tenths / 10.0
            val capped = DamageFormulas.applySoftCap(damage, 100.0)
            assertTrue(capped <= damage, "$damage became $capped")
            assertTrue(capped > previous, "$damage became $capped after $previous")
            previous = capped
        }
    }

    @Test
    fun `slow weapons have a higher boss cap`() {
        assertEquals(100.0, DamageFormulas.bossDamageCap(100.0, attackSpeed = 4.0))
        assertEquals(400.0, DamageFormulas.bossDamageCap(100.0, attackSpeed = 1.0))
        assertEquals(DamageFormulas.bossDamageCap(100.0, 0.5), DamageFormulas.bossDamageCap(100.0, 0.0))
    }

    @Test
    fun `critical hits always deal critical damage, and more with over 100 percent chance`() {
        assertEquals(1, DamageFormulas.criticalTier(0.0, roll = 0.99))
        assertEquals(1, DamageFormulas.criticalTier(50.0, roll = 0.49))
        assertEquals(2, DamageFormulas.criticalTier(250.0, roll = 0.5))
        assertEquals(3, DamageFormulas.criticalTier(250.0, roll = 0.49))
        assertEquals(2.0, DamageFormulas.criticalMultiplier(50.0, tier = 2, isJumpAttack = false))
        assertTrue(DamageFormulas.criticalMultiplier(50.0, tier = 1, isJumpAttack = true) > 1.5)
    }

    @Test
    fun `uncharged swings deal far less damage`() {
        assertEquals(1.0, DamageFormulas.chargeMultiplier(1.0))
        assertEquals(1.0, DamageFormulas.chargeMultiplier(DamageFormulas.FULL_CHARGE.toDouble()))
        assertTrue(DamageFormulas.chargeMultiplier(0.5) < 0.3)
        assertTrue(DamageFormulas.chargeMultiplier(0.0) > 0.0)
    }

    @Test
    fun `strength and weakness add up, and weakness never removes all damage`() {
        assertEquals(1.0, DamageFormulas.effectMultiplier(strengthLevel = 1, weaknessLevel = 2))
        assertTrue(DamageFormulas.effectMultiplier(0, 1) < 1.0)
        assertTrue(DamageFormulas.effectMultiplier(0, 200) > 0.0)
    }

    @Test
    fun `defense reduces damage and never increases it`() {
        assertEquals(1.0, DamageFormulas.calculateDefenseDamageMultiplier(0.0))
        assertEquals(0.5, DamageFormulas.calculateDefenseDamageMultiplier(100.0))
        assertEquals(1.0, DamageFormulas.calculateDefenseDamageMultiplier(-500.0))
        assertEquals(200.0, DamageFormulas.calculateEffectiveHealth(100.0, 100.0))
    }
}
