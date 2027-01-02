package xyz.devvydont.smprpg.gui.items

import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.ItemContainerContents
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.items.interfaces.IModularToolComponent
import xyz.devvydont.smprpg.items.tools.ItemDrill
import xyz.devvydont.smprpg.items.tools.drills.FuelTankBlueprint
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.formatting.Symbols

/**
 * Swaps the parts of a drill. A drill can't work without all of its parts, so once it has them they can be swapped but not
 * removed. Parts for a drill that is still incomplete go back to the player.
 */
class MenuModularToolModify(player: Player, private val blueprint: ItemDrill, private val drill: ItemStack) : MenuBase(player, 1) {

    init {
        sounds.setMenuOpen(Sound.BLOCK_ANVIL_USE, 1f, .5f)
        sounds.setMenuClose(Sound.ITEM_ARMOR_EQUIP_GENERIC, 1f, .5f)
        render()
    }

    override val itemSlots: Iterable<Int> get() = PART_SLOTS

    override fun canPlace(slotIndex: Int, item: ItemStack): Boolean = when (ItemService.blueprint(item)) {
        is FuelTankBlueprint -> slotIndex == PART_SLOTS.last()
        is IModularToolComponent -> slotIndex != PART_SLOTS.last()
        else -> false
    }

    override fun canTake(slotIndex: Int): Boolean = installedParts() == null

    override fun canMoveOwnItem(item: ItemStack): Boolean = item != drill

    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        event.titleOverride(
            ComponentUtils.merge(
                ComponentUtils.create(Symbols.OFFSET_NEG_1 + Symbols.TOOL_MODIFICATION_MENU, NamedTextColor.WHITE),
                ComponentUtils.create(
                    Symbols.OFFSET_NEG_128 + Symbols.OFFSET_NEG_32 + Symbols.OFFSET_NEG_2 + "Tool Modification",
                    NamedTextColor.BLACK
                )
            )
        )
        setMaxStackSize(1)
    }

    override fun handleItemsChanged() {
        saveParts()
    }

    override fun handleItemsOnClose() {
        if (!saveParts())
            returnItems()
    }

    private fun render() {
        setBorderFull()
        val parts = drill.getData(DataComponentTypes.CONTAINER)?.contents().orEmpty()
        for ((index, slot) in PART_SLOTS.withIndex())
            setSlot(slot, parts.getOrNull(index) ?: ItemStack.empty())
    }

    /** The parts in the menu, or null if any is missing. */
    private fun installedParts(): List<ItemStack>? =
        PART_SLOTS.mapNotNull { slot -> getItem(slot)?.takeUnless { it.isEmpty } }.takeIf { it.size == PART_SLOTS.size }

    /**
     * @return False if a part is missing. The drill then forgets the others too, so that the menu holds the only copy of them.
     */
    private fun saveParts(): Boolean {
        val parts = installedParts()
        if (parts == null) {
            drill.unsetData(DataComponentTypes.CONTAINER)
            return false
        }

        drill.setData(DataComponentTypes.CONTAINER, ItemContainerContents.containerContents(parts))
        drill.editPersistentDataContainer { data ->
            for ((key, part) in PART_KEYS.zip(parts)) {
                val component = ItemService.blueprint(part) as? IModularToolComponent ?: continue
                data.set(key, PersistentDataType.STRING, component.attrKey)
            }
        }
        blueprint.updateItemData(drill)
        return true
    }

    private companion object {
        val PART_SLOTS = listOf(3, 4, 5)

        /** In the same order as the slots. */
        val PART_KEYS = listOf(ItemDrill.drillBaseKey, ItemDrill.drillHeadKey, ItemDrill.drillTankKey)
    }
}
