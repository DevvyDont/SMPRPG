package xyz.devvydont.smprpg.events.damage

import org.bukkit.damage.DamageSource
import org.bukkit.entity.Entity
import org.bukkit.entity.Projectile
import org.bukkit.event.Event
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityDamageEvent.DamageCause

/** Who hit whom, and how. Shared by the events before and after the damage is dealt. */
abstract class HitEvent(
    val originalEvent: EntityDamageEvent,

    @JvmField val damaged: Entity,

    /** Who attacked. For a projectile this is the shooter. It is null for the environment, such as fire or falling. */
    @JvmField val dealer: Entity?,

    @JvmField val projectile: Projectile?,

    /** How many times critical damage applies. 0 if the hit isn't critical. */
    val criticalTier: Int,
) : Event() {

    val cause: DamageCause get() = originalEvent.cause
    val damageSource: DamageSource get() = originalEvent.damageSource
    val isCritical: Boolean get() = criticalTier > 0

    /** True if something other than the attacker itself hit the target, such as an arrow. */
    val isIndirect: Boolean get() = damageSource.isIndirect
}
