package xyz.devvydont.smprpg.services

import xyz.devvydont.smprpg.ability.handlers.passive.AbyssalAnnihilationListener
import xyz.devvydont.smprpg.ability.handlers.passive.AnglerListener
import xyz.devvydont.smprpg.ability.listeners.DamageAuraCollideListener
import xyz.devvydont.smprpg.ability.listeners.FangSpellDamageListener
import xyz.devvydont.smprpg.ability.listeners.FireballCollideListener
import xyz.devvydont.smprpg.ability.listeners.HealingAuraCollideListener
import xyz.devvydont.smprpg.ability.listeners.HotShotProjectileCollideListener
import xyz.devvydont.smprpg.ability.listeners.ShardStrikeCollideListener
import xyz.devvydont.smprpg.ability.listeners.WitherSkullProjectileCollideListener
import xyz.devvydont.smprpg.lifecycle.Lifecycle

/**
 * Provides global functionality to interact with the ability mechanic of the plugin.
 * Mostly used for instantiating important events for certain abilities to function.
 */
class AbilityService : IService {

    override fun setup(lifecycle: Lifecycle) {
        lifecycle.listen(
            HotShotProjectileCollideListener(),
            AnglerListener(),
            AbyssalAnnihilationListener(),
            WitherSkullProjectileCollideListener(),
            ShardStrikeCollideListener(),
            FireballCollideListener(),
            FangSpellDamageListener(),
            DamageAuraCollideListener(),
            HealingAuraCollideListener(),
        )
    }
}
