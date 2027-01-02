package xyz.devvydont.smprpg.items.data

import io.papermc.paper.datacomponent.item.KineticWeapon
import io.papermc.paper.datacomponent.item.Tool
import io.papermc.paper.registry.keys.tags.BlockTypeTagKeys
import net.kyori.adventure.util.TriState
import org.bukkit.Sound
import org.bukkit.inventory.EquipmentSlotGroup
import xyz.devvydont.smprpg.items.ItemClassification
import xyz.devvydont.smprpg.util.items.ToolGlobals

/** What a piece of equipment does only because of its type. */
object EquipmentComponents {

    /** Keeps vanilla from breaking blocks, because `BlockBreakingService` does that. */
    private const val ALMOST_NO_SPEED = 0.0001f

    private const val SPEAR_FORWARD_MOVEMENT = 0.38f
    private const val SPEAR_KNOCKBACK_SPEED = 5.1f
    private const val SPEAR_DAMAGE_SPEED = 4.6f
    private const val ANY_SPEED = 0.0f

    /** The equipment types that item files support, and where each one has to be for its stats to count. */
    val ACTIVE_SLOTS: Map<ItemClassification, EquipmentSlotGroup> = mapOf(
        ItemClassification.PICKAXE to EquipmentSlotGroup.MAINHAND,
        ItemClassification.AXE to EquipmentSlotGroup.MAINHAND,
        ItemClassification.HOE to EquipmentSlotGroup.MAINHAND,
        ItemClassification.SHOVEL to EquipmentSlotGroup.MAINHAND,
        ItemClassification.SWORD to EquipmentSlotGroup.MAINHAND,
        ItemClassification.HATCHET to EquipmentSlotGroup.MAINHAND,
        ItemClassification.SPEAR to EquipmentSlotGroup.MAINHAND,
        ItemClassification.BOW to EquipmentSlotGroup.HAND,
        ItemClassification.HELMET to EquipmentSlotGroup.HEAD,
        ItemClassification.CHESTPLATE to EquipmentSlotGroup.CHEST,
        ItemClassification.LEGGINGS to EquipmentSlotGroup.LEGS,
        ItemClassification.BOOTS to EquipmentSlotGroup.FEET,
    )

    private val PLAIN_TOOL: Tool = Tool.tool().build()

    private val HATCHET: Tool = Tool.tool().defaultMiningSpeed(ALMOST_NO_SPEED).build()

    private val PICKAXE: Tool = Tool.tool()
        .addRule(Tool.rule(ToolGlobals.blockRegistry.getTag(BlockTypeTagKeys.MINEABLE_PICKAXE), ALMOST_NO_SPEED, TriState.TRUE))
        .build()

    /** Replaces the vanilla mining rules of the item's material. Null for everything that isn't a tool. */
    fun toolFor(classification: ItemClassification): Tool? = when (classification) {
        ItemClassification.AXE, ItemClassification.HOE, ItemClassification.SHOVEL -> PLAIN_TOOL
        ItemClassification.HATCHET -> HATCHET
        ItemClassification.PICKAXE -> PICKAXE
        else -> null
    }

    fun kineticWeaponFor(spear: SpearDefinition): KineticWeapon = KineticWeapon.kineticWeapon()
        .delayTicks(spear.delay)
        .damageMultiplier(spear.damageMultiplier)
        .forwardMovement(SPEAR_FORWARD_MOVEMENT)
        .dismountConditions(KineticWeapon.condition(spear.dismountTicks, spear.dismountSpeed, ANY_SPEED))
        .knockbackConditions(KineticWeapon.condition(spear.knockbackTicks, SPEAR_KNOCKBACK_SPEED, ANY_SPEED))
        .damageConditions(KineticWeapon.condition(spear.damageTicks, ANY_SPEED, SPEAR_DAMAGE_SPEED))
        .sound(Sound.ITEM_SPEAR_USE)
        .hitSound(Sound.ITEM_SPEAR_HIT)
        .build()
}
