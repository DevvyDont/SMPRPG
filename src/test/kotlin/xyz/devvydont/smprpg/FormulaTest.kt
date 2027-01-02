package xyz.devvydont.smprpg

import xyz.devvydont.smprpg.entity.EntityGlobals
import xyz.devvydont.smprpg.entity.components.EntityConfiguration
import xyz.devvydont.smprpg.services.EntityDamageCalculatorService
import xyz.devvydont.smprpg.skills.SkillGlobals
import xyz.devvydont.smprpg.util.rng.WeightedSelector
import java.util.Random
import kotlin.math.abs
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/** The numbers that progression and combat are built on. */
class FormulaTest {

    @Test
    fun `each skill level costs at least as much as the one before`() {
        for (level in 1..MAX_LEVEL)
            assertTrue(SkillGlobals.getExperienceForLevel(level) >= SkillGlobals.getExperienceForLevel(level - 1), "level $level")
    }

    @Test
    fun `total experience is the sum of every level`() {
        val total = (1..MAX_LEVEL).sumOf { SkillGlobals.getExperienceForLevel(it).toLong() }
        assertEquals(total, SkillGlobals.getCumulativeExperienceForLevel(MAX_LEVEL).toLong())
        assertEquals(0, SkillGlobals.getCumulativeExperienceForLevel(0))
    }

    @Test
    fun `mob health rises with every level`() {
        for (level in 1..EntityGlobals.NATURAL_ENTITY_LEVEL_CAP)
            assertTrue(EntityGlobals.calculateExpectedEntityEhp(level) > EntityGlobals.calculateExpectedEntityEhp(level - 1), "level $level")
    }

    @Test
    fun `rounded health never falls as health rises`() {
        var previous = 0L
        for (health in 0..MAX_ROUNDED_HEALTH step ROUNDED_HEALTH_STEP) {
            val rounded = EntityGlobals.softRoundHealth(health.toDouble())
            assertTrue(rounded >= previous, "$health became $rounded after $previous")
            previous = rounded
        }
    }

    @Test
    fun `scaling a mob to another level keeps its strength relative to that level`() {
        val base = EntityConfiguration.builder().withLevel(20).withHealth(6_300).withDamage(70).build()
        val scaled = EntityConfiguration.scale(base, 50)
        fun relativeHealth(config: EntityConfiguration) =
            config.baseHealth.toDouble() / EntityGlobals.calculateExpectedEntityEhp(config.baseLevel)

        assertEquals(50, scaled.baseLevel)
        assertEquals(relativeHealth(base), relativeHealth(scaled), relativeHealth(base) * ROUNDING_TOLERANCE)
    }

    @Test
    fun `defense reduces damage and never increases it`() {
        assertEquals(1.0, EntityDamageCalculatorService.calculateDefenseDamageMultiplier(0.0))
        assertEquals(0.5, EntityDamageCalculatorService.calculateDefenseDamageMultiplier(100.0))
        assertEquals(1.0, EntityDamageCalculatorService.calculateDefenseDamageMultiplier(-500.0))
    }

    @Test
    fun `weighted rolls follow their weights`() {
        val selector = WeightedSelector<String>()
        selector.add("common", 9.0)
        selector.add("rare", 1.0)
        selector.add("disabled", 0.0)

        val random = Random(1)
        val rolls = List(ROLLS) { selector.roll(random) }
        val rareShare = rolls.count { it.Element() == "rare" } / ROLLS.toDouble()

        assertEquals(2, selector.size())
        assertTrue(abs(rareShare - 0.1) < 0.01, "rare was rolled $rareShare of the time")
        assertEquals(0.1, rolls.first { it.Element() == "rare" }.Probability())
    }

    private companion object {
        const val MAX_LEVEL = 100
        const val MAX_ROUNDED_HEALTH = 2_000_000
        const val ROUNDED_HEALTH_STEP = 7
        const val ROUNDING_TOLERANCE = 0.05
        const val ROLLS = 100_000
    }
}
