package xyz.devvydont.smprpg.damage

import org.bukkit.entity.AbstractArrow
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.entity.EntityDamageEvent.DamageCause
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.items.interfaces.ICantCrit
import xyz.devvydont.smprpg.services.AttributeService
import xyz.devvydont.smprpg.services.ItemService
import kotlin.random.Random

/** Decides which hits are critical, and how much damage that adds. */
internal object CriticalHits {

    /** How many times critical damage applies to this hit, or 0 if it isn't critical. */
    fun rollTier(cause: DamageCause, attacker: Entity, projectile: Projectile?): Int {
        // Arrows were decided when they were shot.
        val isCritical = if (projectile is AbstractArrow) projectile.isCritical else isCriticalMelee(cause, attacker)
        if (!isCritical)
            return 0
        return DamageFormulas.criticalTier(chance(attacker), Random.nextDouble())
    }

    /** Whether an attacker gets a critical hit from their stats alone. */
    fun rollChance(attacker: Entity): Boolean = Random.nextDouble(100.0) < chance(attacker)

    fun multiplier(attacker: Entity, tier: Int): Double {
        val damage = (attacker as? LivingEntity)?.let { AttributeService.instance.getAttribute(it, AttributeWrapper.CRITICAL_DAMAGE)?.value }
        if (damage == null)
            return DamageFormulas.criticalMultiplier(DamageFormulas.DEFAULT_CRITICAL_DAMAGE, 1, isJumpAttack(attacker))
        return DamageFormulas.criticalMultiplier(damage, tier, isJumpAttack(attacker))
    }

    /** Attacks in the air hit harder, but slow down the next ones. */
    fun isJumpAttack(attacker: Entity): Boolean = attacker is LivingEntity && !attacker.isOnGround

    private fun isCriticalMelee(cause: DamageCause, attacker: Entity): Boolean {
        if (cause != DamageCause.ENTITY_ATTACK)
            return false
        if (attacker is Player && meleeCharge(attacker) < DamageFormulas.FULL_CHARGE)
            return false
        val weapon = (attacker as? LivingEntity)?.equipment?.itemInMainHand
        if (weapon != null && ItemService.blueprint(weapon) is ICantCrit)
            return false
        return isFalling(attacker) || rollChance(attacker)
    }

    private fun isFalling(attacker: Entity): Boolean = !attacker.isOnGround && attacker.velocity.y < 0

    private fun chance(attacker: Entity): Double =
        (attacker as? LivingEntity)?.let { AttributeService.instance.getAttribute(it, AttributeWrapper.CRITICAL_CHANCE)?.value } ?: 0.0
}
