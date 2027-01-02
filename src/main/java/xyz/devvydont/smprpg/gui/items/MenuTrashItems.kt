package xyz.devvydont.smprpg.gui.items

import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.formatting.Symbols

class MenuTrashItems(player: Player) : MenuBase(player, 6) {
    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        // Prepare the inventory
        event.titleOverride(
            ComponentUtils.merge(
                ComponentUtils.create(
                    Symbols.OFFSET_NEG_32 + Symbols.OFFSET_NEG_16 + Symbols.TRASH_MENU,
                    NamedTextColor.WHITE
                ),
                ComponentUtils.create(
                    Symbols.OFFSET_NEG_128 + Symbols.OFFSET_NEG_32 + Symbols.OFFSET_NEG_8 + Symbols.OFFSET_NEG_4 + "Trash Items",
                    Symbols.INVENTORY_TITLE_COLOR
                )
            )
        )
        this.setMaxStackSize(100)

        // Render the UI
        this.clear()
    }

    override val itemSlots = 0..<inventorySize

    override fun canShiftClick(item: ItemStack): Boolean = !ValuableItemWarning.warn(player, item, "trash")

    override fun handleItemsOnClose() {
        var itemCount = 0
        for (itemStack in this.items) {
            if (itemStack == null) {
                continue
            }

            itemCount += itemStack.amount
            itemStack.amount = 0
        }

        this.player.sendMessage(
            ComponentUtils.success(
                ComponentUtils.merge(
                    ComponentUtils.create("You trashed ", NamedTextColor.GREEN),
                    ComponentUtils.create(itemCount.toString(), NamedTextColor.AQUA),
                    ComponentUtils.create(" items!", NamedTextColor.GREEN)
                )
            )
        )
    }
}
