package xyz.devvydont.smprpg.listeners.block

import org.bukkit.GameEvent
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import xyz.devvydont.smprpg.block.entity.StationBlockEntityController

/** Passes events in the menus of station blocks to the station. */
class StationListener : Listener {

    @EventHandler(ignoreCancelled = true)
    @Suppress("unused")
    private fun onClick(event: InventoryClickEvent) {
        StationBlockEntityController.of(event.inventory)?.handleClick(event)
    }

    @EventHandler(ignoreCancelled = true)
    @Suppress("unused")
    private fun onDrag(event: InventoryDragEvent) {
        StationBlockEntityController.of(event.inventory)?.handleDrag(event)
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    @Suppress("unused")
    private fun onOpen(event: InventoryOpenEvent) {
        val station = StationBlockEntityController.of(event.inventory) ?: return
        station.announce(GameEvent.CONTAINER_OPEN, event.player)
        (event.player as? Player)?.let { station.onOpened(it) }
    }

    @EventHandler
    @Suppress("unused")
    private fun onClose(event: InventoryCloseEvent) {
        StationBlockEntityController.of(event.inventory)?.announce(GameEvent.CONTAINER_CLOSE, event.player)
    }
}
