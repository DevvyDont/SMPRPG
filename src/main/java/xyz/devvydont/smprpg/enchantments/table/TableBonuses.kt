package xyz.devvydont.smprpg.enchantments.table

import kotlin.math.ceil
import kotlin.random.Random

/** What the runes below an enchanting table do, given how many count for each effect. */
data class TableBonuses(
    private val potential: Int = 0,
    private val ambition: Int = 0,
    private val memorization: Int = 0,
    private val greed: Int = 0,
    private val insight: Int = 0,
    private val fortuity: Int = 0,
    val divinity: Int = 0,
) {
    val magicProficiency: Int get() = potential * PROFICIENCY_PER_POTENTIAL + insight * PROFICIENCY_PER_INSIGHT

    val allowsBlessings: Boolean get() = divinity >= DIVINITY_FOR_BLESSINGS

    fun requiredLevel(power: Int): Int = (power * (1 - ambition * LEVEL_DISCOUNT_PER_AMBITION)).toInt()

    fun reagentAmount(amount: Int): Int = ceil(amount * (1 - greed * REAGENT_DISCOUNT_PER_GREED)).toInt()

    fun rollExtraLevel(random: Random): Boolean = random.nextDouble() < fortuity * EXTRA_LEVEL_CHANCE_PER_FORTUITY

    fun rollKeepScroll(random: Random): Boolean = random.nextDouble() < memorization * KEEP_SCROLL_CHANCE_PER_MEMORIZATION

    companion object {
        const val DIVINITY_FOR_BLESSINGS = 4

        private const val PROFICIENCY_PER_POTENTIAL = 2
        private const val PROFICIENCY_PER_INSIGHT = 8
        private const val LEVEL_DISCOUNT_PER_AMBITION = 0.02
        private const val REAGENT_DISCOUNT_PER_GREED = 0.015
        private const val EXTRA_LEVEL_CHANCE_PER_FORTUITY = 0.0025
        private const val KEEP_SCROLL_CHANCE_PER_MEMORIZATION = 0.05
    }
}
