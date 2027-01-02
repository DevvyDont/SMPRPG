package xyz.devvydont.smprpg.damage

import org.bukkit.attribute.Attribute
import org.bukkit.entity.EnderPearl
import org.bukkit.entity.LivingEntity
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityDamageEvent.DamageCause
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.entity.base.BossInstance
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.util.listeners.ToggleableListener
import kotlin.math.max

/**
 * Damage from the world itself, such as fire and falling. Most of it takes a share of the target's health, because health
 * gets far too high for vanilla's numbers to matter.
 */
internal object EnvironmentalDamage {

    private const val PEARL_HALF_HEARTS = 3
    private const val EXPLOSION_MULTIPLIER = 5
    private const val DEFAULT_SAFE_FALL = 3.0

    /** Null if this isn't environmental damage, or vanilla's number is fine. */
    fun of(event: EntityDamageEvent): Double? {
        val damaged = event.entity as? LivingEntity
            ?: return null
        val halfHeart = SMPRPG.getService(EntityService::class.java).getEntityInstance(damaged).halfHeartValue
        if (event is EntityDamageByEntityEvent && event.damager is EnderPearl)
            return halfHeart * PEARL_HALF_HEARTS

        val halfHearts = halfHearts(event.cause)
        return when {
            halfHearts != null -> halfHeart * halfHearts
            event.cause == DamageCause.FALL -> halfHeart * unsafeFall(damaged) / 2
            event.cause == DamageCause.BLOCK_EXPLOSION -> event.damage * EXPLOSION_MULTIPLIER
            else -> null
        }
    }

    /** How many half hearts of health each hit takes, or null if it isn't a share of health. */
    fun halfHearts(cause: DamageCause): Double? = when (cause) {
        DamageCause.FIRE, DamageCause.FIRE_TICK, DamageCause.DROWNING, DamageCause.CAMPFIRE, DamageCause.HOT_FLOOR,
        DamageCause.STARVATION, DamageCause.FREEZE -> 1.0
        DamageCause.POISON, DamageCause.WORLD_BORDER, DamageCause.SUFFOCATION, DamageCause.CRAMMING -> 2.0
        DamageCause.WITHER -> 2.5
        DamageCause.LAVA -> 3.0
        DamageCause.VOID -> 5.0
        else -> null
    }

    /** Causes that would kill anyone within a second if they didn't make the target invulnerable for a moment. */
    fun dealsDamageEveryTick(cause: DamageCause): Boolean = when (cause) {
        DamageCause.FIRE, DamageCause.LAVA, DamageCause.MELTING, DamageCause.HOT_FLOOR, DamageCause.FIRE_TICK,
        DamageCause.CRAMMING, DamageCause.SUFFOCATION, DamageCause.CONTACT, DamageCause.CAMPFIRE, DamageCause.WORLD_BORDER,
        DamageCause.STARVATION, DamageCause.VOID, DamageCause.DRYOUT, DamageCause.DROWNING, DamageCause.WITHER,
        DamageCause.FREEZE, DamageCause.POISON -> true
        else -> false
    }

    /** How many blocks someone fell beyond what they can take unharmed. */
    fun unsafeFall(entity: LivingEntity): Double {
        val safeFall = entity.getAttribute(Attribute.SAFE_FALL_DISTANCE)?.value ?: DEFAULT_SAFE_FALL
        return max(0.0, entity.fallDistance - safeFall)
    }
}

/** The exceptions to environmental damage. */
class EnvironmentalDamageListener : ToggleableListener() {

    @EventHandler(priority = EventPriority.LOW)
    @Suppress("unused")
    private fun onBossHurtByEnvironment(event: EntityDamageEvent) {
        if (EnvironmentalDamage.halfHearts(event.cause) == null || event.entity !is LivingEntity)
            return
        if (SMPRPG.getService(EntityService::class.java).getEntityInstance(event.entity) is BossInstance<*>)
            event.isCancelled = true
    }

    @EventHandler
    @Suppress("unused")
    private fun onSafeFall(event: EntityDamageEvent) {
        val damaged = event.entity as? LivingEntity
            ?: return
        if (event.cause == DamageCause.FALL && EnvironmentalDamage.unsafeFall(damaged) <= 0)
            event.isCancelled = true
    }

    /** Poison never kills. */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    @Suppress("unused")
    private fun onPoison(event: DamageCalculationEvent) {
        if (event.cause != DamageCause.POISON || event.damaged !is LivingEntity)
            return
        if (event.finalDamage > event.damaged.health)
            event.limitDamage(max(0.0, event.damaged.health - 1))
    }
}
