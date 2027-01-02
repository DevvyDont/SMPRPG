package xyz.devvydont.smprpg.block.entity

import net.minecraft.core.Direction
import net.minecraft.world.SimpleContainer
import net.minecraft.world.WorldlyContainer
import net.minecraft.world.item.ItemStack
import org.bukkit.craftbukkit.inventory.CraftItemStack
import org.bukkit.inventory.InventoryHolder

/** The items of a station block. This is a vanilla container because hoppers and droppers only work with those. */
class StationContainer(val station: StationBlockEntityController<*>, private val layout: StationLayout, holder: InventoryHolder) :
    SimpleContainer(layout.size, holder), WorldlyContainer {

    override fun getSlotsForFace(side: Direction): IntArray = when (side) {
        Direction.DOWN -> intArrayOf(layout.outputSlot)
        Direction.UP -> layout.ingredientSlots.toIntArray()
        else -> intArrayOf(layout.extraSlot)
    }

    override fun canPlaceItemThroughFace(slot: Int, item: ItemStack, side: Direction?): Boolean =
        station.canPlace(slot, CraftItemStack.asBukkitMirror(item))

    override fun canTakeItemThroughFace(slot: Int, item: ItemStack, side: Direction): Boolean = slot == layout.outputSlot

    override fun setChanged() {
        super.setChanged()
        station.onItemsChanged()
    }

    /** Sets an item without treating it as a change, for decoration and for items that were just loaded. */
    fun setSilently(slot: Int, item: org.bukkit.inventory.ItemStack?) {
        items[slot] = CraftItemStack.asNMSCopy(item)
    }
}
