package xyz.devvydont.smprpg.events.damage

import org.bukkit.event.HandlerList

/** A hit went through for this much damage. For reactions such as healing the attacker, sounds and popups. */
class DamageDealtEvent(
    calculation: DamageCalculationEvent,
    val damage: Double,

    /** True if absorption took the hit, so the target lost no health. */
    val wasAbsorbed: Boolean,
) : HitEvent(calculation.originalEvent, calculation.damaged, calculation.dealer, calculation.projectile, calculation.criticalTier) {

    override fun getHandlers(): HandlerList = handlerList

    companion object {
        @JvmStatic
        val handlerList: HandlerList = HandlerList()
    }
}
