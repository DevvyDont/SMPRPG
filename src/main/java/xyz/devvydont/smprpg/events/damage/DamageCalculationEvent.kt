package xyz.devvydont.smprpg.events.damage

import org.bukkit.entity.Entity
import org.bukkit.entity.Projectile
import org.bukkit.event.Cancellable
import org.bukkit.event.HandlerList
import org.bukkit.event.entity.EntityDamageEvent
import xyz.devvydont.smprpg.damage.DamageCalculation
import xyz.devvydont.smprpg.damage.DamageStage

/**
 * Collects everything that changes the damage of a hit. This is the only place to do so: never set the damage of a Bukkit
 * event. Fired once per hit, for attacks and for the environment, after Bukkit's own listeners had a chance to cancel it.
 *
 * - **Up to `HIGH`:** change the damage or cancel. The order doesn't matter, except that the last [base] counts.
 * - **`HIGHEST`:** read [finalDamage], and limit it if needed.
 * - To react to a hit, listen to [DamageDealtEvent] instead.
 */
class DamageCalculationEvent(
    originalEvent: EntityDamageEvent,
    damaged: Entity,
    dealer: Entity?,
    projectile: Projectile?,
    criticalTier: Int,
    private val calculation: DamageCalculation,
) : HitEvent(originalEvent, damaged, dealer, projectile, criticalTier), Cancellable {

    /** The damage before anything is added or multiplied. */
    var base: Double by calculation::base

    val finalDamage: Double get() = calculation.total

    fun multiplyDamage(stage: DamageStage, multiplier: Double) = calculation.multiply(stage, multiplier)
    fun addDamage(damage: Double) = calculation.addFlat(damage)

    /** See [DamageCalculation.addBonus]. A negative share reduces damage. */
    fun addBonusDamage(share: Double) = calculation.addBonus(share)

    /** See [DamageCalculation.fix]. */
    fun fixDamage(damage: Double) = calculation.fix(damage)

    /** See [DamageCalculation.capSoftly]. */
    fun capDamageSoftly(cap: Double) = calculation.capSoftly(cap)

    /** See [DamageCalculation.limitTo]. */
    fun limitDamage(maximum: Double) = calculation.limitTo(maximum)

    override fun isCancelled(): Boolean = originalEvent.isCancelled

    override fun setCancelled(cancel: Boolean) {
        originalEvent.isCancelled = cancel
    }

    override fun getHandlers(): HandlerList = handlerList

    companion object {
        @JvmStatic
        val handlerList: HandlerList = HandlerList()
    }
}
