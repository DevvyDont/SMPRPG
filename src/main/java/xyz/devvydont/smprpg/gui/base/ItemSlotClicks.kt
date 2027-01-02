package xyz.devvydont.smprpg.gui.base

import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack

/**
 * The rules for moving items in an inventory where only some slots hold items, and the rest are decoration. Menus and
 * station blocks share them.
 *
 * Only actions listed here are allowed, so new ones that Minecraft adds stay blocked until someone checks them.
 *
 * @property itemSlots The slots that hold items.
 * @property canPlace Whether an item may go into one of those slots.
 * @property canTake Whether one of those slots may be emptied.
 * @property canMoveOwnItem Whether players may move this item around in their own inventory.
 * @property shiftClickSlots Where a shift-clicked item goes. It is refused if there are none.
 */
class ItemSlotClicks(
    private val inventory: Inventory,
    private val itemSlots: () -> Iterable<Int>,
    private val canPlace: (Int, ItemStack) -> Boolean,
    private val canTake: (Int) -> Boolean = { true },
    private val canMoveOwnItem: (ItemStack) -> Boolean = { true },
    private val shiftClickSlots: (ItemStack) -> Iterable<Int>,
) {

    /** Whether a click may go through. Shift-clicks into the inventory are carried out here, since vanilla ignores the rules. */
    fun handle(event: InventoryClickEvent): Boolean {
        if (event.click == ClickType.DOUBLE_CLICK)
            return false

        return when (event.clickedInventory) {
            null -> event.action in CURSOR_DROPS
            inventory -> isItemSlotClickAllowed(event)
            else -> handleOwnSlotClick(event)
        }
    }

    /** Whether a drag only touches slots that accept the dragged item. */
    fun allows(event: InventoryDragEvent): Boolean =
        event.rawSlots.filter { it < inventory.size }.all { it in itemSlots() && canPlace(it, event.oldCursor) }

    private fun isItemSlotClickAllowed(event: InventoryClickEvent): Boolean {
        if (event.slot !in itemSlots())
            return false

        return when (event.action) {
            InventoryAction.NOTHING -> true
            in TAKES_FROM_SLOT -> canTake(event.slot)
            in PLACES_CURSOR -> canPlace(event.slot, event.cursor)
            else -> false
        }
    }

    private fun handleOwnSlotClick(event: InventoryClickEvent): Boolean {
        if (event.action in UNSAFE_ACTIONS)
            return false

        val item = event.currentItem
        if (item == null || item.isEmpty)
            return true

        if (!canMoveOwnItem(item))
            return false

        if (event.action != InventoryAction.MOVE_TO_OTHER_INVENTORY)
            return true

        event.isCancelled = true
        return moveIntoInventory(event, item)
    }

    /**
     * Moves a shift-clicked item into the slots that accept it. Vanilla would also add it to matching items in previews and
     * decorations, which are overwritten later.
     */
    private fun moveIntoInventory(event: InventoryClickEvent, item: ItemStack): Boolean {
        val (occupied, empty) = shiftClickSlots(item).partition { inventory.getItem(it)?.isEmpty == false }
        var remaining = item.amount
        for (slotIndex in occupied + empty)
            remaining -= insert(slotIndex, item, remaining)

        if (remaining == item.amount)
            return false

        event.currentItem = if (remaining > 0) item.asQuantity(remaining) else null
        return true
    }

    /** Adds up to [amount] of an item to a slot, and returns how many fit. */
    private fun insert(slotIndex: Int, item: ItemStack, amount: Int): Int {
        val existing = inventory.getItem(slotIndex)?.takeUnless { it.isEmpty }
        if (existing != null && !existing.isSimilar(item))
            return 0

        val held = existing?.amount ?: 0
        val limit = inventory.maxStackSize.coerceAtMost(item.maxStackSize)
        val inserted = amount.coerceAtMost(limit - held)
        if (inserted <= 0)
            return 0

        inventory.setItem(slotIndex, item.asQuantity(held + inserted))
        return inserted
    }

    private companion object {
        val TAKES_FROM_SLOT = setOf(
            InventoryAction.PICKUP_ALL, InventoryAction.PICKUP_SOME, InventoryAction.PICKUP_HALF, InventoryAction.PICKUP_ONE,
            InventoryAction.DROP_ALL_SLOT, InventoryAction.DROP_ONE_SLOT, InventoryAction.MOVE_TO_OTHER_INVENTORY,
        )
        val PLACES_CURSOR = setOf(
            InventoryAction.PLACE_ALL, InventoryAction.PLACE_SOME, InventoryAction.PLACE_ONE, InventoryAction.SWAP_WITH_CURSOR,
        )
        val CURSOR_DROPS = setOf(InventoryAction.DROP_ALL_CURSOR, InventoryAction.DROP_ONE_CURSOR, InventoryAction.NOTHING)

        /** These can move items in slots other than the clicked one, such as previews or the item that the menu edits. */
        val UNSAFE_ACTIONS = setOf(
            InventoryAction.COLLECT_TO_CURSOR, InventoryAction.HOTBAR_SWAP, InventoryAction.HOTBAR_MOVE_AND_READD,
            InventoryAction.UNKNOWN,
        )
    }
}
