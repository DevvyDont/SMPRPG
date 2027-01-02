package xyz.devvydont.smprpg.smoketest

import net.momirealms.craftengine.bukkit.api.BukkitAdaptor
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks
import net.momirealms.craftengine.core.block.entity.BlockEntityController
import net.momirealms.craftengine.core.util.Key
import net.momirealms.craftengine.core.world.BlockPos
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.entity.Item
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.block.entity.CookingPotBlockEntityController
import xyz.devvydont.smprpg.block.entity.FreezerBlockEntityController
import xyz.devvydont.smprpg.recipe.core.FreezerRecipe
import xyz.devvydont.smprpg.recipe.core.RecipeStationType
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.services.RecipeService

/** Station blocks process the right items and keep hold of them. */
class StationTests {

    fun all() = listOf(
        freezersProduceTheirRecipe(),
        freezersIgnoreUnrelatedOutput(),
        brokenFreezersDropTheirItems(),
    )

    private fun freezersProduceTheirRecipe() = SmokeTest("a freezer produces its recipe") {
        val freezer = Stations.place(Stations.FREEZER, FREEZER_POSITION)
        val recipe = quickestRecipe()
        freezer.setItem(FreezerBlockEntityController.INGREDIENT_SLOT, recipe.input.identifier.resolve()!!.asQuantity(2))
        freezer.setItem(FreezerBlockEntityController.FUEL_SLOT, fuel())
        yield(recipe.time + STATION_MARGIN_TICKS)
        val product = recipe.result.generate()!!
        val output = freezer.getItem(FreezerBlockEntityController.OUTPUT_SLOT)
        expect(output != null && output.isSimilar(product)) { "the output should be $product but was $output" }
        expectEquals(1, freezer.getItem(FreezerBlockEntityController.INGREDIENT_SLOT)?.amount, "ingredients left")
    }

    private fun freezersIgnoreUnrelatedOutput() = SmokeTest("a freezer doesn't add to an unrelated item") {
        val freezer = Stations.place(Stations.FREEZER, FREEZER_POSITION)
        val recipe = quickestRecipe()
        freezer.setItem(FreezerBlockEntityController.INGREDIENT_SLOT, recipe.input.identifier.resolve()!!.asQuantity(2))
        freezer.setItem(FreezerBlockEntityController.FUEL_SLOT, fuel())
        yield(recipe.time / 2L)
        freezer.setItem(FreezerBlockEntityController.OUTPUT_SLOT, item(Material.DIAMOND))
        yield(recipe.time + STATION_MARGIN_TICKS)
        expectEquals(1, freezer.getItem(FreezerBlockEntityController.OUTPUT_SLOT)?.amount, "diamonds in the output slot")
        expectEquals(2, freezer.getItem(FreezerBlockEntityController.INGREDIENT_SLOT)?.amount, "ingredients left")
    }

    private fun brokenFreezersDropTheirItems() = SmokeTest("a broken freezer drops its items") {
        val freezer = Stations.place(Stations.FREEZER, FREEZER_POSITION)
        freezer.setItem(FreezerBlockEntityController.INGREDIENT_SLOT, item(Material.NETHER_STAR, 3))
        val location = Stations.at(FREEZER_POSITION)
        CraftEngineBlocks.remove(location.block)
        yield(MENU_TICKS)
        val dropped = location.getNearbyEntitiesByType(Item::class.java, 4.0)
            .filter { it.itemStack.type == Material.NETHER_STAR }
            .sumOf { it.itemStack.amount }
        expectEquals(3, dropped, "the dropped items")
    }

    private fun quickestRecipe(): FreezerRecipe =
        SMPRPG.getService(RecipeService::class.java).getRegistry()
            .byStation(RecipeStationType.FREEZER)
            .filterIsInstance<FreezerRecipe>()
            .minBy { it.time }

    private fun fuel(): ItemStack = item(Material.SNOWBALL).apply {
        editPersistentDataContainer { it.set(ItemService.FREEZER_FUEL_KEY, PersistentDataType.INTEGER, LONG_BURN_TICKS) }
    }

    private companion object {
        const val FREEZER_POSITION = 0
        const val LONG_BURN_TICKS = 100_000
        const val STATION_MARGIN_TICKS = 20L
    }
}

/** Places stations in a row high above spawn, and finds them again after a restart. */
object Stations {
    val FREEZER: Key = Key.of("smprpg:freezer")
    val COOKING_POT: Key = Key.of("smprpg:cooking_pot")
    private const val HEIGHT = 250.0
    private const val SPACING = 3.0

    fun at(position: Int): Location = Location(Bukkit.getWorlds().first(), position * SPACING, HEIGHT, 0.0)

    /** Puts a new, empty station at a position. */
    fun place(type: Key, position: Int): Inventory {
        val location = at(position)
        location.chunk.load()
        if (CraftEngineBlocks.isCustomBlock(location.block)) {
            inventoryAt(position).clear()
            CraftEngineBlocks.remove(location.block)
        }
        expect(CraftEngineBlocks.place(location, type, false)) { "could not place $type" }
        return inventoryAt(position)
    }

    fun inventoryAt(position: Int): Inventory = when (val controller = controllerAt(position)) {
        is FreezerBlockEntityController -> controller.inventory
        is CookingPotBlockEntityController -> controller.inventory
        else -> throw AssertionError("no station at position $position, but $controller")
    }

    private fun controllerAt(position: Int): BlockEntityController? {
        val location = at(position)
        val storage = BukkitAdaptor.adapt(location.world).storageWorld()
        return storage.getBlockEntityAtIfLoaded(BlockPos(location.blockX, location.blockY, location.blockZ))?.controller
    }
}
