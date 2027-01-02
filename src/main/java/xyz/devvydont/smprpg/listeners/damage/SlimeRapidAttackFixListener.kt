package xyz.devvydont.smprpg.listeners.damage

import org.bukkit.entity.AbstractCubeMob
import org.bukkit.entity.Entity
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.entity.EntityDamageByEntityEvent
import xyz.devvydont.smprpg.util.listeners.ToggleableListener
import java.util.WeakHashMap

/**
 * For whatever reason, slimes and magma cubes have insane attack speeds since their attack logic
 * fires simply for just touching their hitbox. This is a vanilla issue.
 * This listener simply just adds cooldowns to slime attacks.
 */
class SlimeRapidAttackFixListener : ToggleableListener() {

    /** When each slime may attack again, in milliseconds. Entries disappear along with their slime. */
    private val cooldowns = WeakHashMap<Entity, Long>()

    @EventHandler(priority = EventPriority.LOWEST)
    @Suppress("unused")
    fun onSlimeDealtDamage(event: EntityDamageByEntityEvent) {
        if (event.damager !is AbstractCubeMob)
            return
        val cube = event.damager as AbstractCubeMob
        // Check if the cube is on cooldown. If not, set one and allow the event to occur.
        // If they are on cooldown, cancel the event.
        val cooldown = cooldowns[cube] ?: NO_COOLDOWN
        if (cooldown > System.currentTimeMillis()) {
            event.isCancelled = true
            return
        }

        cooldowns[cube] = System.currentTimeMillis() + SLIME_ATTACK_COOLDOWN_MS
    }

    companion object {
        private const val SLIME_ATTACK_COOLDOWN_MS: Long = 1000
        private const val NO_COOLDOWN: Long = 0
    }
}
