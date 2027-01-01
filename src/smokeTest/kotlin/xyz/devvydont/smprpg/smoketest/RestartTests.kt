package xyz.devvydont.smprpg.smoketest

import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.inventory.Inventory
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.block.entity.CookingPotBlockEntityController
import xyz.devvydont.smprpg.block.entity.FreezerBlockEntityController
import xyz.devvydont.smprpg.gui.crafting.MenuCraftingTable
import java.io.File

/** Items must survive a server restart. The first boot runs [preparation], and the second checks the outcome. */
class RestartTests {

    fun preparation() = listOf(
        SmokeTest("prepare stations and an open menu for the restart") {
            Stations.place(Stations.FREEZER, FREEZER_POSITION)
                .setItem(FreezerBlockEntityController.INGREDIENT_SLOT, item(Material.DIAMOND, 7))
            Stations.place(Stations.COOKING_POT, COOKING_POT_POSITION)
                .setItem(CookingPotBlockEntityController.INGREDIENT_SLOTS.first(), item(Material.EMERALD, 6))

            val player = TestPlayer.fresh()
            MenuCraftingTable(player.bukkit).openMenu()
            yield(MENU_TICKS)
            player.menu.setItem(CRAFTING_GRID_SLOT, item(Material.GOLD_INGOT, 5))

            // This plugin is disabled before SMPRPG, which would remove a listener of its own too early.
            Bukkit.getPluginManager().registerEvents(StopObserver(player), SMPRPG.plugin)
        }
    )

    fun all() = listOf(
        SmokeTest("a freezer keeps its items through a restart") {
            val slot = loadStation(FREEZER_POSITION).getItem(FreezerBlockEntityController.INGREDIENT_SLOT)
            expectEquals(7, slot?.amount, "diamonds in the freezer")
        },
        SmokeTest("a cooking pot keeps its items through a restart") {
            val slot = loadStation(COOKING_POT_POSITION).getItem(CookingPotBlockEntityController.INGREDIENT_SLOTS.first())
            expectEquals(6, slot?.amount, "emeralds in the cooking pot")
        },
        SmokeTest("stopping the server returns items from open menus") {
            expectEquals("5", File(HANDOVER_FILE).readText(), "gold ingots in the inventory when the server stopped")
        },
    )

    private suspend fun SequenceScope<Long>.loadStation(position: Int): Inventory {
        Stations.at(position).chunk.load()
        yield(MENU_TICKS)
        return Stations.inventoryAt(position)
    }

    /** Writes down what the player holds once SMPRPG has handled the server stopping. */
    private class StopObserver(private val player: TestPlayer) : Listener {
        @EventHandler(priority = EventPriority.MONITOR)
        @Suppress("unused")
        fun onPluginDisabled(event: PluginDisableEvent) {
            if (event.plugin == SMPRPG.plugin)
                File(HANDOVER_FILE).writeText(player.count(item(Material.GOLD_INGOT)).toString())
        }
    }

    private companion object {
        const val HANDOVER_FILE = "smoke-handover.txt"
        const val FREEZER_POSITION = 1
        const val COOKING_POT_POSITION = 2
        const val CRAFTING_GRID_SLOT = 10
    }
}
