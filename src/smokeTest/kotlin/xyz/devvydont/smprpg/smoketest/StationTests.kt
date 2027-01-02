package xyz.devvydont.smprpg.smoketest

import net.momirealms.craftengine.bukkit.api.BukkitAdaptor
import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks
import net.momirealms.craftengine.core.block.entity.BlockEntityController
import net.momirealms.craftengine.core.util.Key
import net.momirealms.craftengine.core.world.BlockPos
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.block.BlockFace
import org.bukkit.block.Hopper
import org.bukkit.block.data.Directional
import org.bukkit.block.data.Lightable
import org.bukkit.entity.Item
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.block.entity.CookingPotBlockEntityController
import xyz.devvydont.smprpg.block.behaviors.CuttingBoardBehavior
import xyz.devvydont.smprpg.block.entity.FreezerBlockEntityController
import xyz.devvydont.smprpg.block.entity.StationBlockEntityController
import xyz.devvydont.smprpg.block.entity.renderers.ReforgeTableBlockEntityController
import xyz.devvydont.smprpg.block.entity.renderers.ReforgeTableBlockEntityController.ReforgeTableAnimationState
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.recipe.core.CookingPotRecipe
import xyz.devvydont.smprpg.recipe.core.CustomRecipe
import xyz.devvydont.smprpg.recipe.core.CuttingBoardRecipe
import xyz.devvydont.smprpg.recipe.core.CuttingTool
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
        potsAddTheWholeResult(),
        potsWaitForRoom(),
        hoppersOnlyTakeWhatStationsMake(Stations.COOKING_POT, CookingPotBlockEntityController.INGREDIENT_SLOTS.first(), CookingPotBlockEntityController.OUTPUT_SLOT),
        hoppersOnlyTakeWhatStationsMake(Stations.FREEZER, FreezerBlockEntityController.INGREDIENT_SLOT, FreezerBlockEntityController.OUTPUT_SLOT),
        hoppersFillTheRightSlots(Stations.COOKING_POT, BlockFace.UP, item(Material.DIAMOND), CookingPotBlockEntityController.INGREDIENT_SLOTS),
        hoppersFillTheRightSlots(Stations.COOKING_POT, BlockFace.NORTH, item(Material.BOWL), listOf(CookingPotBlockEntityController.PLATING_SLOT)),
        hoppersFillTheRightSlots(Stations.FREEZER, BlockFace.UP, item(Material.DIAMOND), listOf(FreezerBlockEntityController.INGREDIENT_SLOT)),
        sideHoppersOnlyAddFuel(),
        matchingItemsPickUpTheOutput(),
        potsAcceptEveryPlate(),
        cuttingBoardsNeedTheRightTool(),
        openStationsKeepTheirLook(Stations.FREEZER),
        openStationsKeepTheirLook(Stations.COOKING_POT),
        reforgeTablesNoticePlayers(),
        stationsRefuseWrongItems(Stations.FREEZER, listOf(FreezerBlockEntityController.FUEL_SLOT, FreezerBlockEntityController.OUTPUT_SLOT)),
        stationsRefuseWrongItems(Stations.COOKING_POT, listOf(CookingPotBlockEntityController.PLATING_SLOT, CookingPotBlockEntityController.OUTPUT_SLOT)),
        shiftClicksFillStationsOnce(),
    )

    private fun freezersProduceTheirRecipe() = SmokeTest("a freezer produces its recipe") {
        val freezer = Stations.place(Stations.FREEZER, FREEZER_POSITION)
        val recipe = Stations.quickestFreezerRecipe()
        freezer.setItem(FreezerBlockEntityController.INGREDIENT_SLOT, recipe.input.identifier.resolve()!!.asQuantity(2))
        freezer.setItem(FreezerBlockEntityController.FUEL_SLOT, Stations.fuel())
        yield(recipe.time + STATION_MARGIN_TICKS)
        val product = recipe.result.generate()!!
        val output = freezer.getItem(FreezerBlockEntityController.OUTPUT_SLOT)
        expect(output != null && output.isSimilar(product)) { "the output should be $product but was $output" }
        expectEquals(1, freezer.getItem(FreezerBlockEntityController.INGREDIENT_SLOT)?.amount, "ingredients left")
    }

    private fun freezersIgnoreUnrelatedOutput() = SmokeTest("a freezer doesn't add to an unrelated item") {
        val freezer = Stations.place(Stations.FREEZER, FREEZER_POSITION)
        val recipe = Stations.quickestFreezerRecipe()
        freezer.setItem(FreezerBlockEntityController.INGREDIENT_SLOT, recipe.input.identifier.resolve()!!.asQuantity(2))
        freezer.setItem(FreezerBlockEntityController.FUEL_SLOT, Stations.fuel())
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

    private fun potsAddTheWholeResult() = SmokeTest("a cooking pot adds everything a recipe makes to its output") {
        heatStation()
        val pot = Stations.place(Stations.COOKING_POT, STATION_POSITION)
        val recipe = doubleRecipe()
        yield(MENU_TICKS)
        fillPot(pot, recipe)
        yield(recipe.time + STATION_MARGIN_TICKS)
        val output = pot.getItem(CookingPotBlockEntityController.OUTPUT_SLOT)?.amount
        coolStation(pot)
        expectEquals(4, output, "the output of two batches")
    }

    private fun hoppersOnlyTakeWhatStationsMake(type: Key, ingredientSlot: Int, outputSlot: Int) = SmokeTest("hoppers below a ${type.value()} only take its output") {
        val station = Stations.place(type, HOPPER_POSITION)
        station.setItem(ingredientSlot, item(Material.DIAMOND, 3))
        station.setItem(outputSlot, item(Material.EMERALD, 2))
        val hopper = placeHopper(BlockFace.DOWN)
        yield(HOPPER_TICKS)
        val taken = hopper.amounts()
        val left = station.getItem(ingredientSlot)?.amount
        clearStation(station)
        expectEquals(mapOf(Material.EMERALD to 2), taken, "what the hopper took")
        expectEquals(3, left, "diamonds left in the ingredient slot")
    }

    private fun hoppersFillTheRightSlots(type: Key, face: BlockFace, accepted: ItemStack, slots: List<Int>) =
        SmokeTest("hoppers on the ${face.name.lowercase()} of a ${type.value()} fill the right slots") {
            val station = Stations.place(type, HOPPER_POSITION)
            yield(MENU_TICKS)
            val before = station.contents
            val hopper = placeHopper(face)
            hopper.setItem(0, accepted.asQuantity(2))
            yield(HOPPER_TICKS)
            val changed = station.contents.indices.filter { station.getItem(it)?.isSimilar(accepted) == true && before[it] == null }
            val moved = changed.sumOf { station.getItem(it)!!.amount }
            clearStation(station)
            expect(changed.isNotEmpty() && slots.containsAll(changed)) { "the items went to slots $changed instead of $slots" }
            expectEquals(2, moved, "items moved")
        }

    private fun sideHoppersOnlyAddFuel() = SmokeTest("hoppers next to a freezer only add fuel") {
        val station = Stations.place(Stations.FREEZER, HOPPER_POSITION)
        yield(MENU_TICKS)
        val hopper = placeHopper(BlockFace.NORTH)
        hopper.setItem(0, item(Material.DIAMOND, 2))
        hopper.setItem(1, Stations.fuel())
        yield(HOPPER_TICKS)
        val inFuelSlot = station.getItem(FreezerBlockEntityController.FUEL_SLOT)
        val left = hopper.amounts()
        clearStation(station)
        expect(inFuelSlot?.type == Material.SNOWBALL) { "the fuel slot holds $inFuelSlot" }
        expectEquals(mapOf(Material.DIAMOND to 2), left, "what the hopper kept")
    }

    /** Puts a hopper that points at the station next to it. */
    private fun placeHopper(face: BlockFace): Inventory {
        val block = Stations.at(HOPPER_POSITION).block.getRelative(face)
        block.blockData = Bukkit.createBlockData(Material.HOPPER) {
            (it as Directional).facing = if (face == BlockFace.DOWN) BlockFace.DOWN else face.oppositeFace
        }
        return (block.getState(false) as Hopper).inventory
    }

    private fun Inventory.amounts(): Map<Material, Int> =
        contents.filterNotNull().groupBy { it.type }.mapValues { (_, items) -> items.sumOf { it.amount } }

    /** Removes everything a check added, so that nothing drops into the next one. */
    private fun clearStation(station: Inventory) {
        val block = Stations.at(HOPPER_POSITION).block
        for (face in listOf(BlockFace.UP, BlockFace.DOWN, BlockFace.NORTH)) {
            val neighbor = block.getRelative(face)
            (neighbor.getState(false) as? Hopper)?.inventory?.clear()
            neighbor.type = Material.AIR
        }
        station.clear()
    }

    private fun stationsRefuseWrongItems(type: Key, slots: List<Int>) = SmokeTest("a ${type.value()} refuses items that don't belong in a slot") {
        val station = Stations.place(type, STATION_POSITION)
        val player = TestPlayer.fresh()
        yield(MENU_TICKS)
        val diamond = item(Material.DIAMOND)
        val ways = mapOf<String, (Int) -> Unit>(
            "click" to { player.bukkit.setItemOnCursor(diamond); player.leftClick(it) },
            "drag" to { player.bukkit.setItemOnCursor(diamond); player.drag(it) },
            "offhand swap" to { player.bukkit.inventory.setItemInOffHand(diamond); player.offhandSwap(it) },
            "number key" to { player.bukkit.inventory.setItem(0, diamond); player.hotbarSwap(it, 0) },
        )
        val accepted = ArrayList<String>()
        for (slot in slots) {
            for ((name, use) in ways) {
                player.bukkit.openInventory(station)
                use(slot)
                if (station.contents.any { it?.type == Material.DIAMOND })
                    accepted.add("$name in slot $slot")
                station.contents.forEachIndexed { index, item -> if (item?.type == Material.DIAMOND) station.setItem(index, null) }
                player.reset()
            }
        }
        expect(accepted.isEmpty()) { "these put a diamond in: $accepted" }
    }

    private fun matchingItemsPickUpTheOutput() = SmokeTest("clicking a station's output with the same item picks it up") {
        val player = TestPlayer.fresh()
        val station = Stations.place(Stations.FREEZER, STATION_POSITION)
        yield(MENU_TICKS)
        station.setItem(FreezerBlockEntityController.OUTPUT_SLOT, item(Material.DIAMOND, 3))
        player.bukkit.openInventory(station)
        player.bukkit.setItemOnCursor(item(Material.DIAMOND, 2))
        player.leftClick(FreezerBlockEntityController.OUTPUT_SLOT)
        val held = player.cursor.amount
        val left = station.getItem(FreezerBlockEntityController.OUTPUT_SLOT)
        player.reset()
        expectEquals(5, held, "diamonds on the cursor")
        expect(left == null) { "$left is still in the output" }
    }

    private fun potsAcceptEveryPlate() = SmokeTest("players can put everything a dish is served in into a cooking pot") {
        val pot = Stations.place(Stations.COOKING_POT, STATION_POSITION)
        val player = TestPlayer.fresh()
        yield(MENU_TICKS)
        val plates = recipes<CookingPotRecipe>(RecipeStationType.COOKING_POT).mapNotNull { it.plating }.distinct()
        val refused = plates.filter { plate ->
            player.bukkit.openInventory(pot)
            player.bukkit.setItemOnCursor(plate.resolve()!!)
            player.leftClick(CookingPotBlockEntityController.PLATING_SLOT)
            val placed = pot.getItem(CookingPotBlockEntityController.PLATING_SLOT)
            pot.setItem(CookingPotBlockEntityController.PLATING_SLOT, null)
            player.reset()
            placed == null
        }
        expect(plates.size > 1 && refused.isEmpty()) { "the pot refused $refused of $plates" }
    }

    private fun openStationsKeepTheirLook(type: Key) = SmokeTest("a ${type.value()} looks the same while it is open") {
        val station = Stations.place(type, STATION_POSITION)
        val player = TestPlayer.fresh()
        yield(MENU_TICKS)
        val before = station.contents.map { it?.clone() }
        player.bukkit.openInventory(station)
        yield(HOPPER_TICKS)
        val changed = before.indices.filter { station.getItem(it) != before[it] }
        player.reset()
        expect(before.count { it != null } >= DRAWN_SLOTS) { "the menu was never drawn" }
        expect(changed.isEmpty()) { "the items in slots $changed changed" }
    }

    /** Only the first step, because BetterModel doesn't finish animations that no client can see. */
    private fun reforgeTablesNoticePlayers() = SmokeTest("a reforge table reacts to a player who comes near") {
        val location = Stations.at(REFORGE_POSITION)
        val player = TestPlayer.fresh()
        player.bukkit.teleport(location.clone().add(0.5, FAR_FROM_TABLE, 0.5))
        expect(CraftEngineBlocks.place(location, Key.of("smprpg:reforge_table"), false)) { "could not place the table" }
        val table = Stations.controllerAt(REFORGE_POSITION) as ReforgeTableBlockEntityController
        yield(MENU_TICKS)
        val stateAlone = table.currState
        repeat(REFORGE_TICKS) {
            player.bukkit.teleport(location.clone().add(0.5, NEAR_TABLE, 0.5))
            yield(1L)
        }
        val stateNearPlayer = table.currState
        CraftEngineBlocks.remove(location.block)
        player.reset()
        expectEquals(ReforgeTableAnimationState.IDLE, stateAlone, "the table alone")
        expectEquals(ReforgeTableAnimationState.INTO_HAMMER, stateNearPlayer, "the table near a player")
    }

    private fun cuttingBoardsNeedTheRightTool() = SmokeTest("a cutting board needs the tool of its recipe") {
        val tools = mapOf(
            item(Material.IRON_AXE) to CuttingTool.AXE,
            ItemService.generate(CustomItemType.COPPER_HATCHET) to CuttingTool.AXE,
            item(Material.IRON_SHOVEL) to CuttingTool.SHOVEL,
            ItemService.generate(CustomItemType.IRON_KNIFE) to CuttingTool.KNIFE,
            item(Material.STICK) to null,
            ItemStack.empty() to null,
        )
        val wrong = ArrayList<String>()
        for (recipe in recipes<CuttingBoardRecipe>(RecipeStationType.CUTTING_BOARD).distinctBy { it.tool }) {
            val input = recipe.input.identifier.resolve()!!
            for ((item, tool) in tools) {
                val canCut = CuttingBoardBehavior.recipeFor(input, item) != null
                if (canCut != (tool == recipe.tool))
                    wrong.add("${item.type} on ${recipe.input.identifier}, which needs ${recipe.tool}")
            }
        }
        expect(wrong.isEmpty()) { "wrong results for $wrong" }
    }

    private fun potsWaitForRoom() = SmokeTest("a cooking pot waits until the whole result fits") {
        heatStation()
        val pot = Stations.place(Stations.COOKING_POT, STATION_POSITION)
        val recipe = doubleRecipe()
        yield(MENU_TICKS)
        fillPot(pot, recipe)
        val almostFull = recipe.result.generate()!!.let { it.asQuantity(it.maxStackSize - 1) }
        pot.setItem(CookingPotBlockEntityController.OUTPUT_SLOT, almostFull)
        yield(recipe.time.toLong())
        val output = pot.getItem(CookingPotBlockEntityController.OUTPUT_SLOT)?.amount
        val ingredients = pot.getItem(CookingPotBlockEntityController.INGREDIENT_SLOTS.first())?.amount
        coolStation(pot)
        expectEquals(almostFull.amount, output, "the output")
        expectEquals(recipe.ingredients.first().amount * 2, ingredients, "ingredients left")
    }

    private fun doubleRecipe(): CookingPotRecipe =
        recipes<CookingPotRecipe>(RecipeStationType.COOKING_POT).first { it.result.amount == 2 }

    /** Adds the ingredients for two batches. */
    private fun fillPot(pot: Inventory, recipe: CookingPotRecipe) {
        recipe.ingredients.zip(CookingPotBlockEntityController.INGREDIENT_SLOTS).forEach { (ingredient, slot) ->
            pot.setItem(slot, ingredient.identifier.resolve()!!.asQuantity(ingredient.amount * 2))
        }
        recipe.plating?.let { pot.setItem(CookingPotBlockEntityController.PLATING_SLOT, it.resolve()!!.asQuantity(2)) }
    }

    private fun heatStation() {
        Stations.at(STATION_POSITION).block.getRelative(BlockFace.DOWN).blockData =
            Bukkit.createBlockData(Material.FURNACE) { (it as Lightable).isLit = true }
    }

    private fun coolStation(pot: Inventory) {
        pot.clear()
        Stations.at(STATION_POSITION).block.getRelative(BlockFace.DOWN).type = Material.AIR
    }

    private fun shiftClicksFillStationsOnce() = SmokeTest("shift-clicking moves an item into a station once") {
        val player = TestPlayer.fresh()
        for (type in listOf(Stations.FREEZER, Stations.COOKING_POT)) {
            val station = Stations.place(type, STATION_POSITION)
            yield(MENU_TICKS)
            player.bukkit.inventory.setItem(0, item(Material.DIAMOND, 10))
            player.bukkit.openInventory(station)
            player.shiftClick(player.ownSlot(0))
            yield(MENU_TICKS)
            val moved = station.contents.filterNotNull().filter { it.type == Material.DIAMOND }.sumOf { it.amount }
            val left = player.count(item(Material.DIAMOND))
            player.reset()
            station.contents.forEachIndexed { slot, item -> if (item?.type == Material.DIAMOND) station.setItem(slot, null) }
            expectEquals(10, moved, "diamonds in the ${type.value()}")
            expectEquals(0, left, "diamonds left with the player")
        }
    }

    private companion object {
        const val FREEZER_POSITION = 0
        const val STATION_POSITION = 5
        const val HOPPER_POSITION = 7
        const val HOPPER_TICKS = 40L
        const val DRAWN_SLOTS = 20
        const val REFORGE_POSITION = 8
        const val REFORGE_TICKS = 10
        const val NEAR_TABLE = 1.0
        const val FAR_FROM_TABLE = 30.0
        const val STATION_MARGIN_TICKS = 20L
    }
}

/** Places stations in a row high above spawn, and finds them again after a restart. */
object Stations {
    val FREEZER: Key = Key.of("smprpg:freezer")
    val COOKING_POT: Key = Key.of("smprpg:cooking_pot")
    private const val LONG_BURN_TICKS = 100_000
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
        is StationBlockEntityController<*> -> controller.inventory
        else -> throw AssertionError("no station at position $position, but $controller")
    }

    fun controllerAt(position: Int): BlockEntityController? {
        val location = at(position)
        val storage = BukkitAdaptor.adapt(location.world).storageWorld()
        return storage.getBlockEntityAtIfLoaded(BlockPos(location.blockX, location.blockY, location.blockZ))?.controller
    }

    fun quickestFreezerRecipe(): FreezerRecipe = recipes<FreezerRecipe>(RecipeStationType.FREEZER).minBy { it.time }

    fun fuel(): ItemStack = item(Material.SNOWBALL).apply {
        editPersistentDataContainer { it.set(ItemService.FREEZER_FUEL_KEY, PersistentDataType.INTEGER, LONG_BURN_TICKS) }
    }
}

private inline fun <reified R : CustomRecipe> recipes(station: RecipeStationType): List<R> =
    SMPRPG.getService(RecipeService::class.java).getRegistry().byStation(station).filterIsInstance<R>()
