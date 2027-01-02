package xyz.devvydont.smprpg.damage

import org.bukkit.attribute.Attribute
import org.bukkit.entity.EnderPearl
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityDamageEvent.DamageCause
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.entity.base.BossInstance
import xyz.devvydont.smprpg.entity.base.LeveledEntity
import xyz.devvydont.smprpg.events.damage.AbsorptionDamageDealtEvent
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.events.damage.DamageDealtEvent
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.util.listeners.ToggleableListener
import java.util.WeakHashMap

/**
 * Replaces vanilla damage with our own. This is the only class that writes damage to Bukkit's events.
 *
 * Each hit goes through Bukkit's damage event once:
 * 1. At `LOWEST`, hits on someone who was hit a moment ago are cancelled.
 * 2. At `HIGHEST`, after every other listener had a chance to cancel the hit, [DamageCalculationEvent] works out the damage.
 * 3. At `MONITOR`, the hit is certain. Absorption takes it if there is any, and [DamageDealtEvent] tells everyone else.
 */
class DamageListener : ToggleableListener() {

    private class PendingHit(val calculation: DamageCalculationEvent, val hitsAbsorption: Boolean)

    /** Hits between the last two steps. Hits can cause other hits, so there can be several. */
    private val pendingHits = WeakHashMap<EntityDamageEvent, PendingHit>()

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    @Suppress("unused")
    private fun onHitWhileInvulnerable(event: EntityDamageByEntityEvent) {
        val damaged = event.entity as? LivingEntity
            ?: return
        if (damaged.noDamageTicks > 0 && damaged.noDamageTicks * 2 > damaged.maximumNoDamageTicks)
            event.isCancelled = true
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    @Suppress("unused")
    private fun onCalculateDamage(event: EntityDamageEvent) {
        if (event.entity !is LivingEntity && event !is EntityDamageByEntityEvent)
            return

        // Decided first, because effects that save the target can also give it absorption.
        val hitsAbsorption = leveled(event.entity).absorptionHealth > 0
        val calculation = calculate(event)
        calculation.callEvent()
        if (calculation.isCancelled)
            return

        replaceDamage(event, calculation.finalDamage)
        setInvulnerability(event)
        pendingHits[event] = PendingHit(calculation, hitsAbsorption)
    }

    @EventHandler(priority = EventPriority.MONITOR)
    @Suppress("unused")
    private fun onDamageDealt(event: EntityDamageEvent) {
        val hit = pendingHits.remove(event)
            ?: return
        if (event.isCancelled)
            return

        val damage = hit.calculation.finalDamage
        if (hit.hitsAbsorption)
            hitAbsorption(event, damage)
        DamageDealtEvent(hit.calculation, damage, hit.hitsAbsorption).callEvent()
    }

    private fun calculate(event: EntityDamageEvent): DamageCalculationEvent {
        val damager = (event as? EntityDamageByEntityEvent)?.damager
        val projectile = damager as? Projectile
        val dealer = if (event.cause == DamageCause.PROJECTILE) projectile?.shooter as? LivingEntity ?: damager else damager
        // Ender pearls hurt whoever threw them, like a fall. Nobody is attacking.
        val attacker = if (damager is EnderPearl) null else dealer

        val criticalTier = if (attacker == null) 0 else CriticalHits.rollTier(event.cause, attacker, projectile)
        val calculation = DamageCalculation(BaseDamage.of(event))
        if (attacker != null)
            AttackModifiers.apply(calculation, event, attacker, criticalTier)
        return DamageCalculationEvent(event, event.entity, attacker, projectile, criticalTier, calculation)
    }

    private fun hitAbsorption(event: EntityDamageEvent, damage: Double) {
        val damaged = event.entity as? LivingEntity
            ?: return
        val leveled = leveled(damaged)
        leveled.addAbsorptionHealth(-damage)
        replaceDamage(event, ABSORBED_DAMAGE)
        AbsorptionDamageDealtEvent(damaged, damage, leveled.absorptionHealth <= 0).callEvent()
    }

    /** Removes the changes vanilla makes for armor, effects and enchantments, which we have our own versions of. */
    @Suppress("DEPRECATION") // Nothing else can turn vanilla's modifiers off: setting the damage normally applies them again.
    private fun replaceDamage(event: EntityDamageEvent, damage: Double) {
        for (modifier in EntityDamageEvent.DamageModifier.entries)
            if (event.isApplicable(modifier))
                event.setDamage(modifier, 0.0)
        event.setDamage(EntityDamageEvent.DamageModifier.BASE, damage)
    }

    /** Decides how long the target can't be hit again. Armor makes this longer. */
    private fun setInvulnerability(event: EntityDamageEvent) {
        val damaged = event.entity as? LivingEntity
            ?: return
        val leveled = leveled(damaged)
        val isBoss = leveled is BossInstance<*>

        if (EnvironmentalDamage.dealsDamageEveryTick(event.cause) && !isBoss) {
            damaged.noDamageTicks = ENVIRONMENT_INVULNERABILITY_TICKS
            if (damaged.maximumNoDamageTicks == 0)
                damaged.maximumNoDamageTicks = ENVIRONMENT_INVULNERABILITY_TICKS
            return
        }

        // The environment can't change how often a boss can be attacked.
        if (isBoss && event !is EntityDamageByEntityEvent)
            return

        val armor = damaged.getAttribute(Attribute.ARMOR)?.value ?: 0.0
        damaged.maximumNoDamageTicks = leveled.getInvincibilityTicks() + (armor * INVULNERABILITY_TICKS_PER_ARMOR).toInt()
    }

    private fun leveled(entity: Entity): LeveledEntity<*> =
        SMPRPG.getService(EntityService::class.java).getEntityInstance(entity)

    private companion object {
        /** Damage of zero would skip the hurt animation and knockback. */
        const val ABSORBED_DAMAGE = 0.0001
        const val ENVIRONMENT_INVULNERABILITY_TICKS = 20
        const val INVULNERABILITY_TICKS_PER_ARMOR = 2
    }
}
