package xyz.devvydont.smprpg.gui.items

import net.kyori.adventure.util.TriState
import org.bukkit.Material
import org.bukkit.Sound as BukkitSound
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.gui.base.Pager
import xyz.devvydont.smprpg.items.interfaces.IItemContainer
import xyz.devvydont.smprpg.services.ItemService.Companion.blueprint

class MenuContainer(player: Player, private val blueprint: IItemContainer, private val backpack: ItemStack) :
    MenuBase(player, 6) {
    private val pager = Pager(contentSlots.size)

    init {
        this.sounds.setMenuOpen(BukkitSound.ITEM_ARMOR_EQUIP_LEATHER, 1f, .5f)
        this.sounds.setMenuClose(BukkitSound.ITEM_ARMOR_EQUIP_GENERIC, 1f, .5f)
        this.sounds.setPagePrevious(BukkitSound.ITEM_ARMOR_EQUIP_LEATHER, 1f, .8f)
        this.sounds.setPageNext(BukkitSound.ITEM_ARMOR_EQUIP_LEATHER, 1f, 1.3f)
        render()
    }

    fun render() {
        this.setSlots(BORDER_VOID)

        // Clone all the items stored in the meta to this inventory.
        // Once we do this, this inventory becomes the source of truth!
        val items = blueprint.getStoredItems(backpack, true)

        for ((slot, item) in contentSlots.zip(pager.pageOf(items.take(blueprint.getSlots()))))
            this.setSlot(slot, item)

        // Now add some buttons. It is important these don't interfere with the storage.
        this.setBackButton(49)
        this.setPageButtons(pager, this::render, beforeTurn = this::savePage)
    }

    fun savePage() {
        // Query the items so we can replace them.

        val items = blueprint.getStoredItems(backpack, true)

        // Whatever is present in our interface is going to replace the items we just retrieved.
        var containerIndex: Int = pager.index * pager.pageSize
        for (interfaceSlotIndex in contentSlots) {
            // If we are out of bounds of the container, we should stop.

            if (containerIndex >= blueprint.getSlots()) break

            // Whatever is stored in the interface should replace the item in the list.
            var itemInInterface = getItem(interfaceSlotIndex)
            if (itemInInterface == null) itemInInterface = ItemStack.of(Material.AIR)

            items[containerIndex] = itemInInterface
            containerIndex++
        }

        // Items have been replaced for the subsection we care about. We can update the items.
        blueprint.setStoredItems(backpack, items)
    }

    /** The slots that the current page really has. The last page can be shorter than the others. */
    override val itemSlots: Iterable<Int>
        get() = contentSlots.take((blueprint.getSlots() - pager.index * pager.pageSize).coerceAtLeast(0))

    /** Admins may store illegal items to fix broken ones, but never the backpack itself. */
    override fun canPlace(slotIndex: Int, item: ItemStack): Boolean {
        if (item == backpack)
            return false
        return !isIllegalStorageItem(item) || player.permissionValue("smprpg.storage.stackbypass") == TriState.TRUE
    }

    override fun canMoveOwnItem(item: ItemStack): Boolean = item != backpack

    override fun handleClickDenied() = playInvalidAnimation()

    /** Saved right away, because a dying player's drops are decided before the menu closes. */
    override fun handleItemsChanged() = savePage()

    override fun handleItemsOnClose() = savePage()

    private fun isIllegalStorageItem(item: ItemStack): Boolean =
        blueprint(item) is IItemContainer
            || item.type == Material.BUNDLE
            || item.type.name.lowercase().contains("shulker_box")

    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        event.titleOverride(blueprint.getInterfaceTitleComponent())
        event.inventory.maxStackSize = blueprint.getStackSize()
    }
}
