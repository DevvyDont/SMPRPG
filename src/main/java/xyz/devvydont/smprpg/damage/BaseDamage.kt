package xyz.devvydont.smprpg.damage

import org.bukkit.attribute.Attribute
import org.bukkit.entity.AbstractArrow
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.entity.Projectile
import org.bukkit.event.entity.EntityDamageByEntityEvent
import org.bukkit.event.entity.EntityDamageEvent
import org.bukkit.event.entity.EntityDamageEvent.DamageCause
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.services.AttributeService
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.items.interfaces.IMageBeam
import xyz.devvydont.smprpg.util.time.TickTime

/** Finds the damage a hit starts with, before anything changes it. */
internal object BaseDamage {

    fun of(event: EntityDamageEvent): Double {
        val environmental = EnvironmentalDamage.of(event)
        if (environmental != null)
            return environmental
        return (event as? EntityDamageByEntityEvent)?.let(::ofAttack) ?: event.damage
    }

    /** Whether attacks of this kind use the attacker's strength. Others, such as abilities, bring their own damage. */
    fun usesStrength(cause: DamageCause): Boolean = when (cause) {
        DamageCause.ENTITY_ATTACK, DamageCause.ENTITY_SWEEP_ATTACK, DamageCause.ENTITY_EXPLOSION, DamageCause.SONIC_BOOM -> true
        else -> false
    }

    /** Null if the attack decides its own damage. */
    private fun ofAttack(event: EntityDamageByEntityEvent): Double? {
        val damager = event.damager
        if (damager is AbstractArrow)
            return damager.projectileDamage * speedOf(damager) / DamageFormulas.MAX_ARROW_DAMAGE_VELOCITY
        if (damager is Projectile && event.cause == DamageCause.PROJECTILE)
            return damager.projectileDamage
        if (!usesStrength(event.cause))
            return null

        val attacker = event.damageSource.causingEntity as? LivingEntity
            ?: return null
        val strength = attacker.getAttribute(Attribute.ATTACK_DAMAGE)?.value
            ?: return null
        return if (attacker is Player) withMagic(attacker, strength) else strength
    }

    /** Magic weapons also scale with mana. */
    private fun withMagic(player: Player, strength: Double): Double {
        if (ItemService.blueprint(player.inventory.itemInMainHand) !is IMageBeam)
            return strength
        val mana = SMPRPG.getService(EntityService::class.java).getPlayerInstance(player).mana
        val arcaneRating = AttributeService.instance.getOrCreateAttribute(player, AttributeWrapper.ARCANE_RATING).value
        return DamageFormulas.getIntelligenceScaledDamage(strength, mana, arcaneRating)
    }

    /** In blocks per second. */
    private fun speedOf(arrow: AbstractArrow): Double = arrow.velocity.length() * TickTime.TPS
}
