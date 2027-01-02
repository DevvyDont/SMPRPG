package xyz.devvydont.smprpg.damage

import kotlin.math.floor
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

/** The numbers and formulas behind damage. Nothing here needs a server. */
object DamageFormulas {

    /** Resistance effects add this much defense per level. */
    const val DEFENSE_PER_LEVEL_RESISTANCE: Int = 150

    /** Attacks charged at least this much deal full damage and can be critical. */
    const val FULL_CHARGE: Float = 0.9f

    /** Arrows at this speed, in blocks per second, deal exactly the damage they were shot with. */
    const val MAX_ARROW_DAMAGE_VELOCITY: Double = 60.0

    /** The critical damage of attackers that don't have the attribute, as a percentage. */
    const val DEFAULT_CRITICAL_DAMAGE: Double = 50.0

    /** The defense that halves damage. */
    private const val DEFENSE_FACTOR: Double = 100.0

    private const val PERCENT: Double = 100.0
    private const val UNCHARGED_DAMAGE: Double = 0.05
    private const val STRENGTH_PER_LEVEL: Double = 0.30
    private const val WEAKNESS_PER_LEVEL: Double = 0.15
    private const val WEAKEST_DAMAGE: Double = 0.05
    private const val JUMP_ATTACK_MULTIPLIER: Double = 1.15

    /** Boss damage caps are meant for weapons with this attack speed. Slower weapons may hit harder. */
    const val CAPPED_ATTACK_SPEED: Double = 4.0
    private const val SLOWEST_ATTACK_SPEED: Double = 0.5
    private const val FASTEST_ATTACK_SPEED: Double = 16.0

    /** How much of the damage is left after defense, from 1 for no defense towards 0. */
    fun calculateDefenseDamageMultiplier(defense: Double): Double = DEFENSE_FACTOR / (max(defense, 0.0) + DEFENSE_FACTOR)

    /** How much of the damage defense takes away. */
    fun calculateResistancePercentage(defense: Double): Double = 1.0 - calculateDefenseDamageMultiplier(defense)

    /** How much damage it takes to get through this much health with this much defense. */
    fun calculateEffectiveHealth(health: Double, defense: Double): Double = health / calculateDefenseDamageMultiplier(defense)

    /** Scales magic damage with intelligence. The factor is how strongly, as a percentage. */
    fun getIntelligenceScaledDamage(damage: Double, intelligence: Double, factor: Double): Double =
        damage * (1 + intelligence / PERCENT * (factor / PERCENT))

    /**
     * Uncharged swings lose far more damage than in vanilla. This rewards well-timed hits, and stops spam clicking on
     * bosses, which can be hit at any time.
     */
    fun chargeMultiplier(charge: Double): Double {
        if (charge >= FULL_CHARGE)
            return 1.0
        return UNCHARGED_DAMAGE + (1 - UNCHARGED_DAMAGE) * charge.pow(2)
    }

    /** Levels start at 1, and 0 means the attacker doesn't have the effect. */
    fun effectMultiplier(strengthLevel: Int, weaknessLevel: Int): Double =
        max(WEAKEST_DAMAGE, 1 + strengthLevel * STRENGTH_PER_LEVEL - weaknessLevel * WEAKNESS_PER_LEVEL)

    /**
     * How many times critical damage applies to a hit that is already known to be critical. Every full 100% of critical
     * chance guarantees one, and the rest is the chance of one more.
     * @param roll A random number from 0 up to 1.
     */
    fun criticalTier(criticalChance: Double, roll: Double): Int {
        val guaranteed = floor(criticalChance / PERCENT)
        val extra = if (roll < criticalChance / PERCENT - guaranteed) 1 else 0
        return max(1, guaranteed.toInt() + extra)
    }

    fun criticalMultiplier(criticalDamage: Double, tier: Int, isJumpAttack: Boolean): Double {
        val multiplier = 1 + criticalDamage / PERCENT * tier
        return if (isJumpAttack) multiplier * JUMP_ATTACK_MULTIPLIER else multiplier
    }

    /** The largest hit a boss takes in full. It limits damage per second, so slow weapons get a higher cap. */
    @JvmStatic
    fun bossDamageCap(capAtNormalSpeed: Double, attackSpeed: Double): Double =
        capAtNormalSpeed * CAPPED_ATTACK_SPEED / attackSpeed.coerceIn(SLOWEST_ATTACK_SPEED, FASTEST_ATTACK_SPEED)

    /** Damage above the cap counts for its square root. Small excesses, below 1, would grow instead and count in full. */
    fun applySoftCap(damage: Double, cap: Double): Double {
        if (damage <= cap)
            return damage
        val excess = damage - cap
        return cap + minOf(excess, sqrt(excess))
    }
}
