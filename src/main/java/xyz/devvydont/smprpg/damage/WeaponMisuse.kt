package xyz.devvydont.smprpg.damage

import org.bukkit.Sound
import org.bukkit.entity.LivingEntity
import org.bukkit.event.EventHandler
import org.bukkit.event.entity.EntityDamageEvent.DamageCause
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.listeners.ToggleableListener

/**
 * Minecraft adds up the strength of both hands, and can't tell a bow's strength from a sword's. Without this, holding a
 * second weapon or hitting with a bow would be far too strong.
 */
internal object WeaponMisuse {

    const val DAMAGE_MULTIPLIER = 0.05

    /** True if both hands hold weapons. Bows count as weapons. */
    fun isMisusingHands(entity: LivingEntity): Boolean {
        val equipment = entity.equipment
            ?: return false
        val mainHand = ItemService.blueprint(equipment.itemInMainHand).itemClassification
        val offHand = ItemService.blueprint(equipment.itemInOffHand).itemClassification
        return mainHand.isWeapon && offHand.isWeapon
    }

    fun complain(entity: LivingEntity, message: String) {
        entity.sendMessage(ComponentUtils.error(message))
        entity.world.playSound(entity.location, Sound.ENTITY_ENDERMAN_HURT, 1f, 1.25f)
    }
}

/** Punishes [WeaponMisuse] in melee. */
class WeaponMisuseListener : ToggleableListener() {

    @EventHandler(ignoreCancelled = true)
    @Suppress("unused")
    private fun onMelee(event: DamageCalculationEvent) {
        if (event.cause != DamageCause.ENTITY_ATTACK || event.dealer !is LivingEntity)
            return
        val weapon = event.dealer.equipment?.itemInMainHand
            ?: return

        val complaint = when {
            ItemService.blueprint(weapon).itemClassification.isBow -> "That's not how you use this weapon..."
            WeaponMisuse.isMisusingHands(event.dealer) -> "You seem to be struggling trying to deal damage with the items you are holding..."
            else -> return
        }
        event.multiplyDamage(DamageStage.ATTACK, WeaponMisuse.DAMAGE_MULTIPLIER)
        WeaponMisuse.complain(event.dealer, complaint)
    }
}
