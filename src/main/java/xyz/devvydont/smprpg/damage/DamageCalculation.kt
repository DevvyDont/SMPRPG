package xyz.devvydont.smprpg.damage

import java.util.EnumMap

/** Everything that can multiply the damage of a hit, in the order a hit goes through it. */
enum class DamageStage {
    /** How well the attack was carried out, such as a swing that wasn't fully charged. */
    ATTACK,

    /** Potion effects of the attacker. */
    STRENGTH,
    ENCHANTMENTS,

    /** Passives, reforges and abilities of the items involved. */
    ITEMS,
    CRITICAL,

    /** Whatever protects the target. */
    DEFENSE,

    /** The rules of the world, such as profile difficulty and reduced damage between players. */
    DIFFICULTY,
}

/**
 * Works out the damage of one hit, without needing a server:
 *
 * `(base + flat) * (1 + bonuses) * every stage`, then the soft cap, then the limit.
 *
 * Changes can be made in any order, because nothing is applied before [total] is read.
 */
class DamageCalculation(var base: Double) {

    private val multipliers = EnumMap<DamageStage, Double>(DamageStage::class.java)
    private var flat = 0.0
    private var bonuses = 0.0
    private var fixed: Double? = null
    private var softCap = Double.MAX_VALUE
    private var limit = Double.MAX_VALUE

    val total: Double
        get() {
            val damage = fixed?.times(multiplier(DamageStage.DIFFICULTY))
                ?: ((base + flat) * (1 + bonuses) * DamageStage.entries.fold(1.0) { product, stage -> product * multiplier(stage) })
            return DamageFormulas.applySoftCap(damage, softCap).coerceAtMost(limit).coerceAtLeast(0.0)
        }

    fun multiplier(stage: DamageStage): Double = multipliers[stage] ?: 1.0

    fun multiply(stage: DamageStage, multiplier: Double) {
        multipliers[stage] = multiplier(stage) * multiplier
    }

    fun addFlat(damage: Double) {
        flat += damage
    }

    /** Bonuses add up with each other instead of multiplying. A share of 0.1 is 10% more damage. */
    fun addBonus(share: Double) {
        bonuses += share
    }

    /** Deals exactly this much, whatever the attacker and the target are wearing. Only difficulty still counts. */
    fun fix(damage: Double) {
        fixed = damage
    }

    /** Strongly reduces damage above the cap. */
    fun capSoftly(cap: Double) {
        softCap = minOf(softCap, cap)
    }

    /** Never deals more than this. */
    fun limitTo(maximum: Double) {
        limit = minOf(limit, maximum)
    }
}
