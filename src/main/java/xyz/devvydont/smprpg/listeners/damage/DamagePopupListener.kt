package xyz.devvydont.smprpg.listeners.damage

import org.bukkit.entity.LivingEntity
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.entity.EntityPotionEffectEvent
import org.bukkit.event.entity.EntityRegainHealthEvent
import org.bukkit.potion.PotionEffectType
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.events.damage.AbsorptionDamageDealtEvent
import xyz.devvydont.smprpg.events.damage.DamageDealtEvent
import xyz.devvydont.smprpg.listeners.damage.popup.DamagePopup
import xyz.devvydont.smprpg.listeners.damage.popup.PopupStyleResolver
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.util.listeners.ToggleableListener

/**
 * Listens to every health-related event and delegates the "damage popup" you see floating in the
 * world to the popup subsystem. This class only gathers context and hands it off — the styling
 * lives in [PopupStyleResolver] and the spawning/animation/merging lives in [DamagePopup].
 */
class DamagePopupListener : ToggleableListener() {

    @EventHandler
    @Suppress("unused")
    private fun onDamageDealt(event: DamageDealtEvent) {
        if (event.damaged !is LivingEntity || event.wasAbsorbed)
            return
        val style = PopupStyleResolver.resolveDamage(event.damageSource.damageType, event.cause, event.isCritical, event.criticalTier)
        DamagePopup.spawn(event.damaged, event.damage, style)
    }

    /**
     * Absorption damage. Absorption takes the whole hit, so this replaces the normal popup.
     * @param event The [AbsorptionDamageDealtEvent] event that provides us with relevant context.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    @Suppress("unused")
    private fun onEntityTakeAbsorptionDamage(event: AbsorptionDamageDealtEvent) {
        DamagePopup.spawn(event.victim, event.damage, PopupStyleResolver.absorptionLoss())
    }

    /**
     * Healing. The style is chosen from the regain reason so natural regen and ability lifesteal
     * read differently.
     * @param event The [EntityRegainHealthEvent] that provides us with relevant context.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    @Suppress("unused")
    private fun onRegenerate(event: EntityRegainHealthEvent) {

        // We only care about living entities.
        if (event.entity !is LivingEntity)
            return
        val living = event.entity as LivingEntity

        DamagePopup.spawn(living, event.amount, PopupStyleResolver.resolveHeal(event.regainReason))
    }

    /**
     * Gaining absorption hearts, which our plugin treats as a "temporary armor" mechanic that scales
     * with health.
     * @param event The [EntityPotionEffectEvent] event that provides us with relevant context.
     */
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    @Suppress("unused")
    private fun onPotionEffectUpdate(event: EntityPotionEffectEvent) {

        // We are only concerned with the absorption potion effect.
        val newEffect = event.newEffect
        if (newEffect == null || newEffect.type != PotionEffectType.ABSORPTION)
            return

        // Retrieve the wrapper so we can easily extract health information.
        val leveled = SMPRPG.getService(EntityService::class.java).getEntityInstance(event.entity)

        // The idea is that their absorption hearts are equal in health to their normal hearts.
        val amount = (newEffect.amplifier + 1.0) * leveled.halfHeartValue * ABSORPTION_HEARTS_PER_LEVEL

        DamagePopup.spawn(event.entity, amount, PopupStyleResolver.absorptionGain())
    }

    companion object {
        // How many half-hearts of absorption health each level of the absorption effect grants.
        private const val ABSORPTION_HEARTS_PER_LEVEL = 4
    }
}
