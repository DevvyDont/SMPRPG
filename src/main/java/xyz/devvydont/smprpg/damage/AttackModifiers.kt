package xyz.devvydont.smprpg.damage

import org.bukkit.attribute.Attributable
import org.bukkit.entity.Ageable
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityDamageEvent.DamageCause
import org.bukkit.potion.PotionEffectType
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.services.AttributeService
import xyz.devvydont.smprpg.services.DifficultyService
import xyz.devvydont.smprpg.services.EntityService

/** The modifiers that every attack goes through. Items, enchantments and mobs add theirs by listening to the event. */
internal object AttackModifiers {

    /** Baby mobs are hard to hit, so they deal much less damage up close. */
    private const val BABY_DAMAGE = 0.2

    fun apply(calculation: DamageCalculation, event: EntityDamageEvent, attacker: Entity, criticalTier: Int) {
        calculation.multiply(DamageStage.ATTACK, attackMultiplier(event, attacker))
        calculation.multiply(DamageStage.STRENGTH, effectMultiplier(event.cause, attacker))
        if (criticalTier > 0)
            calculation.multiply(DamageStage.CRITICAL, CriticalHits.multiplier(attacker, criticalTier))
        calculation.multiply(DamageStage.DEFENSE, defenseMultiplier(event.entity))
        calculation.multiply(DamageStage.DIFFICULTY, difficultyMultiplier(event.entity, attacker))
    }

    private fun attackMultiplier(event: EntityDamageEvent, attacker: Entity): Double {
        val cause = event.cause
        val damager = (event as? EntityDamageByEntityEvent)?.damager
        if (damager is Ageable && !damager.isAdult)
            return BABY_DAMAGE
        if (attacker is Player && cause == DamageCause.ENTITY_ATTACK)
            return DamageFormulas.chargeMultiplier(meleeCharge(attacker))
        if (attacker is LivingEntity && cause == DamageCause.ENTITY_SWEEP_ATTACK)
            return AttributeService.instance.getAttribute(attacker, AttributeWrapper.SWEEPING)?.value ?: 1.0
        return 1.0
    }

    private fun effectMultiplier(cause: DamageCause, attacker: Entity): Double {
        if (attacker !is LivingEntity || !BaseDamage.usesStrength(cause))
            return 1.0
        return DamageFormulas.effectMultiplier(
            levelOf(attacker, PotionEffectType.STRENGTH),
            levelOf(attacker, PotionEffectType.WEAKNESS),
        )
    }

    private fun defenseMultiplier(damaged: Entity): Double {
        if (damaged !is Attributable)
            return 1.0
        val defense = SMPRPG.getService(EntityService::class.java).getEntityInstance(damaged).defense
        return DamageFormulas.calculateDefenseDamageMultiplier(defense.toDouble())
    }

    /** Difficulty only changes what players take from everything else. Fights between players are not affected. */
    private fun difficultyMultiplier(damaged: Entity, attacker: Entity): Double {
        if (damaged !is Player || attacker is Player)
            return 1.0
        val difficulty = SMPRPG.getService(DifficultyService::class.java).getDifficulty(damaged)
        return DifficultyService.getDamageMultiplier(difficulty).toDouble()
    }

    private fun levelOf(entity: LivingEntity, effect: PotionEffectType): Int =
        entity.getPotionEffect(effect)?.let { it.amplifier + 1 } ?: 0
}

/**
 * How charged the player's last swing was, from 0 to 1. Don't use [Player.getAttackCooldown] for this: the server resets
 * it before the damage event.
 */
internal fun meleeCharge(player: Player): Double =
    SMPRPG.getService(EntityService::class.java).getPlayerInstance(player).lastMeleeAttackCharge.toDouble()
