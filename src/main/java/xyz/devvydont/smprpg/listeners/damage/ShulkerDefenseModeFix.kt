package xyz.devvydont.smprpg.listeners.damage

import org.bukkit.entity.Shulker
import org.bukkit.event.EventHandler
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.util.listeners.ToggleableListener
import kotlin.math.max
import xyz.devvydont.smprpg.damage.DamageStage

/**
 * We need a way for shulkers to take reduced damage while they aren't peeking.
 */
class ShulkerDefenseModeFix : ToggleableListener() {

    @EventHandler(ignoreCancelled = true)
    @Suppress("unused")
    private fun onShulkerTakeDamageWhileClosed(event: DamageCalculationEvent) {
        if (event.dealer == null || event.damaged !is Shulker)
            return
        val shulker = event.damaged
        val multiplier = max(shulker.peek.toDouble(), .1)
        event.multiplyDamage(DamageStage.DEFENSE, multiplier)
    }
}
