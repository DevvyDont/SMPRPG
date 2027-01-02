package xyz.devvydont.smprpg.items.blueprints.sets.abomination

import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.persistence.PersistentDataType
import xyz.devvydont.smprpg.damage.DamageStage
import xyz.devvydont.smprpg.entity.slayer.shambling.ShamblingAbominationParent
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.events.damage.HitEvent
import xyz.devvydont.smprpg.items.base.SMPItemBlueprint
import xyz.devvydont.smprpg.util.persistence.KeyStore

/** Weapons made to fight shambling abominations are nearly useless against anything else. */
private const val DAMAGE_TO_OTHERS = 0.1

internal fun HitEvent.isMeleeWith(weapon: SMPItemBlueprint): Boolean =
    !isIndirect && dealer is LivingEntity && dealer.equipment?.itemInMainHand?.let(weapon::isItemOfType) == true

internal fun DamageCalculationEvent.applyAbominationSlaying(weapon: SMPItemBlueprint, multiplier: Double) {
    if (isMeleeWith(weapon))
        multiplyDamage(DamageStage.ITEMS, if (isShamblingAbomination(damaged)) multiplier else DAMAGE_TO_OTHERS)
}

/** True for the boss and everything it summons. */
internal fun isShamblingAbomination(entity: Entity): Boolean =
    entity.persistentDataContainer.get(KeyStore.SLAYER_SPAWN_TYPE, PersistentDataType.STRING) == ShamblingAbominationParent.SPAWN_MOB_FLAG
