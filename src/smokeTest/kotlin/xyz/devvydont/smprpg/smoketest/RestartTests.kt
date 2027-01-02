package xyz.devvydont.smprpg.smoketest

import com.google.gson.JsonParser
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.block.BlockFace
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.server.PluginDisableEvent
import org.bukkit.inventory.Inventory
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.block.entity.CookingPotBlockEntityController
import xyz.devvydont.smprpg.block.entity.FreezerBlockEntityController
import xyz.devvydont.smprpg.gui.crafting.MenuCraftingTable
import xyz.devvydont.smprpg.market.MarketService
import xyz.devvydont.smprpg.util.world.ChunkUtil
import java.io.File
import java.security.MessageDigest
import java.util.HexFormat
import java.util.Properties

/** Items must survive a server restart. The first boot runs [preparation], and the second checks the outcome. */
class RestartTests {

    fun preparation() = listOf(
        SmokeTest("prepare outdated, edited and deleted recipe files for the restart") {
            val versions = Properties().apply { RECIPE_VERSIONS.reader().use(::load) }
            OUTDATED_RECIPE.writeText(OLD_CONTENTS)
            val oldHash = MessageDigest.getInstance("SHA-256").digest(OLD_CONTENTS.toByteArray())
            versions.setProperty("recipes/crafting_table/${OUTDATED_RECIPE.name}", HexFormat.of().formatHex(oldHash))
            RECIPE_VERSIONS.writer().use { versions.store(it, null) }

            EDITED_RECIPE.appendText(ADMIN_EDIT)
            expect(DELETED_RECIPE.delete()) { "${DELETED_RECIPE.name} could not be deleted" }
        },
        SmokeTest("prepare a bazaar file that still sells coins for the restart") {
            val structure = JsonParser.parseString(BAZAAR_STRUCTURE.readText()).asJsonObject
            val items = structure.getAsJsonObject("items")
            val coin = items.entrySet().first().value.deepCopy().asJsonObject
            coin.addProperty("key", COIN)
            items.add(COIN, coin)
            BAZAAR_STRUCTURE.writeText(structure.toString())
        },
        SmokeTest("prepare stations and an open menu for the restart") {
            Stations.place(Stations.FREEZER, FREEZER_POSITION)
                .setItem(FreezerBlockEntityController.INGREDIENT_SLOT, item(Material.DIAMOND, 7))
            Stations.place(Stations.COOKING_POT, COOKING_POT_POSITION)
                .setItem(CookingPotBlockEntityController.INGREDIENT_SLOTS.first(), item(Material.EMERALD, 6))

            val burningFreezer = Stations.place(Stations.FREEZER, BURNING_FREEZER_POSITION)
            burningFreezer.setItem(FreezerBlockEntityController.INGREDIENT_SLOT, Stations.quickestFreezerRecipe().input.identifier.resolve())
            burningFreezer.setItem(FreezerBlockEntityController.FUEL_SLOT, Stations.fuel())

            ChunkUtil.markBlockSkillInvalid(Stations.at(PLACED_BLOCK_POSITION).block)

            val player = TestPlayer.fresh()
            MenuCraftingTable(player.bukkit).openMenu()
            yield(MENU_TICKS)
            player.menu.setItem(CRAFTING_GRID_SLOT, item(Material.GOLD_INGOT, 5))
            expect(burningFreezer.getItem(FreezerBlockEntityController.FUEL_SLOT) == null) { "the freezer didn't use its fuel" }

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
        SmokeTest("a freezer keeps running on its last fuel after a restart") {
            val freezer = loadStation(BURNING_FREEZER_POSITION)
            val recipe = Stations.quickestFreezerRecipe()
            freezer.setItem(FreezerBlockEntityController.OUTPUT_SLOT, null)
            freezer.setItem(FreezerBlockEntityController.INGREDIENT_SLOT, recipe.input.identifier.resolve())
            yield(recipe.time + MENU_TICKS)
            expect(freezer.getItem(FreezerBlockEntityController.OUTPUT_SLOT) != null) { "the freezer stopped" }
        },
        SmokeTest("blocks placed by players are remembered through a restart") {
            val block = Stations.at(PLACED_BLOCK_POSITION).block
            expect(ChunkUtil.isBlockSkillInvalid(block)) { "the placed block was forgotten" }
            expect(!ChunkUtil.isBlockSkillInvalid(block.getRelative(BlockFace.UP))) { "the block above it is marked too" }
        },
        SmokeTest("recipe files are updated unless an admin changed them") {
            expect(OUTDATED_RECIPE.readText() != OLD_CONTENTS) { "the outdated recipe was not updated" }
            expect(EDITED_RECIPE.readText().endsWith(ADMIN_EDIT)) { "the edited recipe was overwritten" }
            expect(!DELETED_RECIPE.exists()) { "the deleted recipe came back" }
        },
        SmokeTest("coins from an old bazaar file aren't sold") {
            expect(COIN in BAZAAR_STRUCTURE.readText()) { "the bazaar file was replaced, so this checks nothing" }
            val sold = SMPRPG.getService(MarketService::class.java).bazaarManager.getAllItems().map { it.key }
            expect(sold.isNotEmpty() && COIN !in sold) { "the bazaar sells $COIN, or nothing at all" }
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
        const val PLACED_BLOCK_POSITION = 3
        const val BURNING_FREEZER_POSITION = 4
        const val CRAFTING_GRID_SLOT = 10

        const val COIN = "gold_coin"
        val BAZAAR_STRUCTURE = File(SMPRPG.plugin.dataFolder, "market/bazaar_structure.json")

        const val OLD_CONTENTS = "# An older version of this recipe"
        const val ADMIN_EDIT = "# Edited by an admin"
        val RECIPE_VERSIONS = File(SMPRPG.plugin.dataFolder, "bundled-recipe-versions.properties")
        val RECIPES = File(SMPRPG.plugin.dataFolder, "recipes/crafting_table")
        val OUTDATED_RECIPE = File(RECIPES, "cobalt_hoe.yml")
        val EDITED_RECIPE = File(RECIPES, "orichalcum_hoe.yml")
        val DELETED_RECIPE = File(RECIPES, "cobalt_axe.yml")
    }
}
