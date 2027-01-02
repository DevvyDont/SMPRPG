package xyz.devvydont.smprpg.snapshot

import net.kyori.adventure.text.Component
import org.bukkit.Bukkit
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.LivingEntity
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.attribute.LiveAttribute
import xyz.devvydont.smprpg.damage.DamageFormulas
import xyz.devvydont.smprpg.services.AttributeService
import xyz.devvydont.smprpg.services.EntityService

/**
 * The stats and gear that a player or mob had at one moment. It never changes, and holds nothing that belongs to the running game,
 * so any thread can read it. Treat its items as read-only, and clone one before changing it.
 */
class EntitySnapshot private constructor(
    val name: Component,
    val powerRating: Int,
    /** Includes the defense that effects add, unlike the defense in [stats]. */
    val defense: Int,
    /** Only the stats this entity has. */
    val stats: Map<AttributeWrapper, StatSnapshot>,
    /** Only the slots with something in them. */
    val equipment: Map<EquipmentSlot, ItemStack>,
) {

    val health: Double get() = stats[AttributeWrapper.HEALTH]?.value ?: 0.0

    /** How much damage it takes to kill this entity from full health, counting its defense. */
    val effectiveHealth: Double get() = DamageFormulas.calculateEffectiveHealth(health, defense.toDouble())

    /** The share of incoming damage that [defense] blocks, from 0 to 1. */
    val resistance: Double get() = DamageFormulas.calculateResistancePercentage(defense.toDouble())

    companion object {

        /** Only works on the main thread, where nothing can change halfway through. */
        fun of(entity: LivingEntity): EntitySnapshot {
            check(Bukkit.isPrimaryThread()) { "Snapshots must be taken on the main thread!" }

            val leveled = SMPRPG.getService(EntityService::class.java).getEntityInstance(entity)
            return EntitySnapshot(
                name = entity.name(),
                powerRating = leveled.level,
                defense = leveled.defense,
                stats = statsOf(entity),
                equipment = equipmentOf(entity),
            )
        }

        private fun statsOf(entity: LivingEntity): Map<AttributeWrapper, StatSnapshot> = buildMap {
            for (attribute in AttributeWrapper.entries)
                AttributeService.instance.getAttribute(entity, attribute)?.let { put(attribute, StatSnapshot(it)) }
        }

        private fun equipmentOf(entity: LivingEntity): Map<EquipmentSlot, ItemStack> {
            val equipment = entity.equipment ?: return emptyMap()
            return EquipmentSlot.entries
                .filter(entity::canUseEquipmentSlot)
                .associateWith { equipment.getItem(it).clone() }
                .filterValues { !it.isEmpty }
        }
    }
}

/** One stat of an [EntitySnapshot], and everything that added up to it. */
class StatSnapshot(val baseValue: Double, val value: Double, val modifiers: List<AttributeModifier>) {

    constructor(attribute: LiveAttribute) : this(attribute.baseValue, attribute.value, attribute.modifiers.toList())
}
