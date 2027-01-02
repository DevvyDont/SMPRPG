package xyz.devvydont.smprpg.ability.listeners

import org.bukkit.entity.EvokerFangs
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import xyz.devvydont.smprpg.ability.handlers.FangStrikeAbilityHandler.Companion.ABILITY_SCALING
import xyz.devvydont.smprpg.ability.handlers.FangStrikeAbilityHandler.Companion.DAMAGE
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.damage.DamageFormulas
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.services.AttributeService.Companion.instance
import xyz.devvydont.smprpg.util.listeners.ToggleableListener

/**
 * Handles ability damage scaling for evoker fangs.
 */
class FangSpellDamageListener: ToggleableListener() {

    @EventHandler(priority = EventPriority.LOWEST)
    @Suppress("unused")
    private fun onFangDamageFromPlayer(event: DamageCalculationEvent) {
        val player = (event.dealer as? EvokerFangs)?.owner as? Player
            ?: return
        event.base = DamageFormulas.getIntelligenceScaledDamage(
            DAMAGE.toDouble() + instance.getOrCreateAttribute(player, AttributeWrapper.STRENGTH).value,
            instance.getOrCreateAttribute(player, AttributeWrapper.INTELLIGENCE).value,
            ABILITY_SCALING + instance.getOrCreateAttribute(player, AttributeWrapper.ARCANE_RATING).value
        )
    }
}