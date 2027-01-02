package xyz.devvydont.smprpg.damage

import org.bukkit.Bukkit
import org.bukkit.NamespacedKey
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.events.MeleeAttackEvent
import xyz.devvydont.smprpg.events.damage.DamageDealtEvent
import xyz.devvydont.smprpg.items.interfaces.IMageBeam
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.listeners.ToggleableListener
import xyz.devvydont.smprpg.util.time.TickTime

/** What attackers see and pay for after a hit. */
class AttackEffectsListener : ToggleableListener() {

    @EventHandler
    @Suppress("unused")
    private fun onCriticalHit(event: DamageDealtEvent) {
        if (!event.isCritical)
            return
        val world = event.damaged.world
        world.playSound(event.damaged.location, Sound.ENTITY_PLAYER_ATTACK_CRIT, .5f, 1f)
        world.spawnParticle(Particle.CRIT, event.damaged.location.add(0.0, 1.0, 0.0), 10, 0.25, 0.1, 0.25, 0.25)
    }

    /** Jump attacks deal more damage, so they slow down the next attacks. */
    @EventHandler
    @Suppress("unused")
    private fun onCriticalJumpAttack(event: DamageDealtEvent) {
        if (!event.isCritical || event.dealer !is LivingEntity || !CriticalHits.isJumpAttack(event.dealer))
            return
        val attackSpeed = event.dealer.getAttribute(Attribute.ATTACK_SPEED)
            ?: return
        attackSpeed.removeModifier(JUMP_ATTACK_KEY)
        attackSpeed.addTransientModifier(
            AttributeModifier(JUMP_ATTACK_KEY, JUMP_ATTACK_SLOWDOWN, AttributeModifier.Operation.MULTIPLY_SCALAR_1)
        )
        Bukkit.getScheduler().runTaskLater(SMPRPG.plugin, Runnable { attackSpeed.removeModifier(JUMP_ATTACK_KEY) }, TickTime.seconds(1))
    }

    @EventHandler
    @Suppress("unused")
    private fun onMagicWeaponHit(event: DamageDealtEvent) {
        val player = event.damageSource.causingEntity as? Player
            ?: return
        if (!BaseDamage.usesStrength(event.cause))
            return
        val weapon = ItemService.blueprint(player.inventory.itemInMainHand)
        if (weapon !is IMageBeam)
            return
        val leveled = SMPRPG.getService(EntityService::class.java).getPlayerInstance(player)
        leveled.useMana(weapon.manaCost)
        MeleeAttackEvent(leveled, weapon).callEvent()
    }

    private companion object {
        val JUMP_ATTACK_KEY = NamespacedKey(SMPRPG.plugin, "jump_crit_attack_speed_debuff")
        const val JUMP_ATTACK_SLOWDOWN = -0.25
    }
}
