package xyz.devvydont.smprpg.items.data

import io.papermc.paper.datacomponent.DataComponentTypes
import net.kyori.adventure.key.Key
import org.bukkit.inventory.EquipmentSlotGroup
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.items.ItemClassification
import xyz.devvydont.smprpg.items.attribute.AttributeEntry
import xyz.devvydont.smprpg.items.base.CustomAttributeItem
import xyz.devvydont.smprpg.items.interfaces.IBreakableEquipment
import xyz.devvydont.smprpg.items.interfaces.IEquippableAssetOverride
import xyz.devvydont.smprpg.items.interfaces.IModelOverridden
import xyz.devvydont.smprpg.items.interfaces.IRepairable
import xyz.devvydont.smprpg.items.interfaces.ISkillRequirement
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.skills.SkillType

/** A tool, weapon or piece of armor that is defined in an item file instead of its own class. */
open class EquipmentBlueprint(itemService: ItemService, type: CustomItemType, private val definition: ItemDefinition) :
    CustomAttributeItem(itemService, type), IBreakableEquipment, IRepairable, ISkillRequirement, IModelOverridden {

    override val itemClassification: ItemClassification get() = definition.classification

    override val repairMaterial: MutableCollection<ItemStack>
        get() = definition.repairWith.mapNotNullTo(mutableListOf()) { it.resolve(itemService) }

    override val skillRequirements: MutableMap<SkillType, Int> get() = LinkedHashMap(definition.requirements)

    override val wearsOutOnCrops: Boolean
        get() = definition.classification == ItemClassification.HOE || definition.classification == ItemClassification.HATCHET

    private val displayKey: Key = definition.model ?: IModelOverridden.ofMaterial(definition.basics.material)

    override fun getDisplayKey(): Key = displayKey

    override fun getAttributeModifiers(item: ItemStack?): MutableCollection<AttributeEntry?> =
        definition.stats.mapTo(mutableListOf()) { it.toEntry() }

    override fun getPowerRating(): Int = definition.powerRating

    override fun getActiveSlot(): EquipmentSlotGroup = EquipmentComponents.ACTIVE_SLOTS.getValue(definition.classification)

    override fun getMaxDurability(): Int = definition.durability

    override fun updateItemData(itemStack: ItemStack) {
        super.updateItemData(itemStack)
        EquipmentComponents.toolFor(definition.classification)?.let { itemStack.setData(DataComponentTypes.TOOL, it) }
        definition.spear?.let { itemStack.setData(DataComponentTypes.KINETIC_WEAPON, EquipmentComponents.kineticWeaponFor(it)) }
    }

    companion object {

        fun create(itemService: ItemService, type: CustomItemType, definition: ItemDefinition): EquipmentBlueprint {
            if (definition.wornModel == null)
                return EquipmentBlueprint(itemService, type, definition)
            return WornEquipmentBlueprint(itemService, type, definition, definition.wornModel)
        }
    }
}

/** Armor with its own look on the player. */
private class WornEquipmentBlueprint(
    itemService: ItemService, type: CustomItemType, definition: ItemDefinition, private val wornModel: Key
) : EquipmentBlueprint(itemService, type, definition), IEquippableAssetOverride {

    override fun getAssetId(): Key = wornModel
}
