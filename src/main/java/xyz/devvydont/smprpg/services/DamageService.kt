package xyz.devvydont.smprpg.services

import xyz.devvydont.smprpg.damage.AttackEffectsListener
import xyz.devvydont.smprpg.damage.DamageListener
import xyz.devvydont.smprpg.damage.EnvironmentalDamageListener
import xyz.devvydont.smprpg.damage.ProjectileDamageListener
import xyz.devvydont.smprpg.damage.WeaponMisuseListener
import xyz.devvydont.smprpg.listeners.damage.DamagePopupListener

/** Replaces vanilla damage with our own. Start reading at [DamageListener]. */
class DamageService : IService {

    private val listeners = listOf(
        DamageListener(),
        EnvironmentalDamageListener(),
        ProjectileDamageListener(),
        WeaponMisuseListener(),
        AttackEffectsListener(),
        DamagePopupListener(),
    )

    override fun setup() = listeners.forEach { it.start() }

    override fun cleanup() = listeners.forEach { it.stop() }
}
