package xyz.devvydont.smprpg.smoketest

import org.bukkit.Material
import org.bukkit.block.EnchantingTable
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Item
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.gui.anvil.MenuAnvil
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.gui.crafting.MenuCraftingTable
import xyz.devvydont.smprpg.gui.economy.MenuDeposit
import xyz.devvydont.smprpg.gui.enchantments.MenuEnchantingTable
import xyz.devvydont.smprpg.gui.items.MenuCompressor
import xyz.devvydont.smprpg.gui.items.MenuContainer
import xyz.devvydont.smprpg.gui.items.MenuReforge
import xyz.devvydont.smprpg.gui.items.MenuTomeModification
import xyz.devvydont.smprpg.gui.player.InterfaceWardrobe
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.items.blueprints.equipment.PocketCompressorBlueprint
import xyz.devvydont.smprpg.items.blueprints.resources.scrolls.DynamicEnchantingScroll
import xyz.devvydont.smprpg.items.blueprints.tomes.TomeBlueprint
import xyz.devvydont.smprpg.items.blueprints.tomes.spells.SpellBlueprint
import xyz.devvydont.smprpg.items.interfaces.IItemContainer
import xyz.devvydont.smprpg.market.gui.auction.MenuAuctionCreate
import xyz.devvydont.smprpg.services.EnchantmentService
import xyz.devvydont.smprpg.services.ItemService

/** Which menu slots players can use, and what happens to the items in them. */
class MenuItemSlotTests {

    fun all() = listOf(
        menusBlockEverythingByDefault(),
        shiftClickingKeepsItemsOutOfPreviews(),
        openedBackpacksCannotBeMoved(),
        openedTomesCannotBeMoved(),
        backpacksCannotHoldBackpacks(),
        backpacksKeepTheirItems(),
        backpackItemsSurviveDeathOnce(),
        wardrobesKeepTheirArmor(),
        menusReturnTheirItemsOnce(),
        sellingAsksBeforeTakingEnchantedItems(),
        compressorsNeverHoldItems(),
        enchantingTakesOneNormalClick(),
    )

    /** Forgets to handle clicks, like a new menu might. */
    private class CarelessMenu(player: Player) : MenuBase(player, 1) {
        init {
            setSlot(FIRST_SLOT, DIAMONDS.clone())
        }
    }

    private fun menusBlockEverythingByDefault() = SmokeTest("menus block every click by default") {
        val player = TestPlayer.fresh()
        val ingots = item(Material.IRON_INGOT, 5)
        player.bukkit.inventory.setItem(0, ingots)
        CarelessMenu(player.bukkit).openMenu()
        yield(MENU_TICKS)

        val clicks = listOf<() -> Unit>(
            { player.leftClick(FIRST_SLOT) }, { player.shiftClick(FIRST_SLOT) }, { player.dropFrom(FIRST_SLOT) },
            { player.leftClick(player.ownSlot(0)) }, { player.shiftClick(player.ownSlot(0)) }, { player.dropFrom(player.ownSlot(0)) },
        )
        for ((index, click) in clicks.withIndex()) {
            click()
            yield(MENU_TICKS)
            expectEquals(DIAMONDS, player.menu.getItem(FIRST_SLOT), "the menu's item after click $index")
            expectEquals(5, player.bukkit.inventory.getItem(0)?.amount, "the player's ingots after click $index")
            expect(player.cursor.isEmpty) { "click $index picked something up" }
        }
    }

    private fun shiftClickingKeepsItemsOutOfPreviews() = SmokeTest("shift-clicking keeps items out of previews") {
        val player = TestPlayer.fresh()
        MenuCraftingTable(player.bukkit).openMenu()
        yield(MENU_TICKS)
        player.bukkit.setItemOnCursor(item(Material.OAK_LOG))
        player.leftClick(CRAFTING_GRID_SLOT)
        yield(MENU_TICKS)
        expectEquals(Material.OAK_PLANKS, player.menu.getItem(CRAFTING_RESULT_SLOT)?.type, "the preview")

        val planks = item(Material.OAK_PLANKS, 10)
        player.bukkit.inventory.setItem(0, planks)
        player.shiftClick(player.ownSlot(0))
        yield(MENU_TICKS)
        player.bukkit.closeInventory()
        yield(MENU_TICKS)
        expectEquals(10, player.count(planks), "the player's planks")
    }

    private fun openedBackpacksCannotBeMoved() = SmokeTest("opened backpacks can't be moved") {
        val player = TestPlayer.fresh()
        player.bukkit.inventory.setItem(0, ItemService.generate(CustomItemType.SMALL_BACKPACK))
        openBackpack(player)
        yield(MENU_TICKS)
        for (click in tryToMove(player)) {
            click()
            yield(MENU_TICKS)
            expect(ItemService.blueprint(player.bukkit.inventory.getItem(0) ?: ItemStack.empty()) is IItemContainer) { "the backpack moved" }
        }
    }

    private fun openedTomesCannotBeMoved() = SmokeTest("opened tomes can't be moved, and keep their spells") {
        val player = TestPlayer.fresh()
        player.bukkit.inventory.setItem(0, ItemService.generate(CustomItemType.SIMPLE_TOME))
        openTome(player)
        yield(MENU_TICKS)
        for (click in tryToMove(player)) {
            click()
            yield(MENU_TICKS)
            expect(ItemService.blueprint(player.bukkit.inventory.getItem(0) ?: ItemStack.empty()) is TomeBlueprint) { "the tome moved" }
        }

        val spell = ItemService.generate(CustomItemType.FIREBALL_SPELL)
        player.bukkit.inventory.setItem(1, spell)
        player.bukkit.inventory.setItem(2, item(Material.DIRT))
        player.shiftClick(player.ownSlot(1))
        player.shiftClick(player.ownSlot(2))
        yield(MENU_TICKS)
        player.bukkit.closeInventory()
        expectEquals(0, player.count(spell), "spells outside the tome")
        expectEquals(1, player.count(item(Material.DIRT)), "dirt outside the tome")
        openTome(player)
        yield(MENU_TICKS)
        expectEquals(1, player.menu.contents.filterNotNull().count { ItemService.blueprint(it) is SpellBlueprint }, "spells in the tome")
    }

    private fun backpacksCannotHoldBackpacks() = SmokeTest("backpacks can't hold other backpacks") {
        val player = TestPlayer.fresh()
        player.bukkit.inventory.setItem(0, ItemService.generate(CustomItemType.SMALL_BACKPACK))
        player.bukkit.inventory.setItem(1, ItemService.generate(CustomItemType.MEDIUM_BACKPACK))
        openBackpack(player)
        yield(MENU_TICKS)
        player.shiftClick(player.ownSlot(1))
        yield(MENU_TICKS)
        player.bukkit.setItemOnCursor(ItemService.generate(CustomItemType.LARGE_BACKPACK))
        player.leftClick(BACKPACK_FIRST_SLOT)
        yield(MENU_TICKS)
        expect(player.menu.contents.filterNotNull().none { ItemService.blueprint(it) is IItemContainer }) { "a backpack went inside" }
    }

    private fun backpacksKeepTheirItems() = SmokeTest("backpacks keep their items on every page") {
        val player = TestPlayer.fresh()
        val dirt = item(Material.DIRT, 50)
        val stone = item(Material.STONE, 50)
        player.bukkit.inventory.setItem(0, ItemService.generate(CustomItemType.LARGE_BACKPACK))
        player.bukkit.inventory.setItem(1, dirt)
        player.bukkit.inventory.setItem(2, stone)
        openBackpack(player)
        yield(MENU_TICKS)
        val stackSize = player.menu.maxStackSize
        player.shiftClick(player.ownSlot(1))
        yield(MENU_TICKS)
        expect(player.menu.contents.filterNotNull().filter { it.isSimilar(dirt) }.all { it.amount <= stackSize }) { "a stack is too large" }
        player.leftClick(NEXT_PAGE_SLOT)
        yield(MENU_TICKS)
        player.shiftClick(player.ownSlot(2))
        yield(MENU_TICKS)
        player.bukkit.closeInventory()
        yield(MENU_TICKS)
        for (stack in listOf(dirt, stone)) {
            expectEquals(50, stored(player, stack) + player.count(stack), "all of the ${stack.type}")
            expect(stored(player, stack) > 0) { "no ${stack.type} was stored" }
        }
    }

    private fun backpackItemsSurviveDeathOnce() = SmokeTest("dying with an open backpack keeps its items once") {
        val player = TestPlayer.fresh()
        val scrap = item(Material.NETHERITE_SCRAP, 7)
        player.bukkit.inventory.setItem(0, ItemService.generate(CustomItemType.SMALL_BACKPACK))
        player.bukkit.inventory.setItem(1, scrap)
        openBackpack(player)
        yield(MENU_TICKS)
        player.shiftClick(player.ownSlot(1))
        yield(MENU_TICKS)
        expectEquals(7, stored(player, scrap), "scrap saved while the backpack is open")

        player.bukkit.health = 0.0
        yield(MENU_TICKS)
        val drops = player.bukkit.getNearbyEntities(5.0, 5.0, 5.0).filterIsInstance<Item>()
        val items = drops.map { it.itemStack } + player.bukkit.inventory.contents.filterNotNull()
        val loose = items.filter { it.isSimilar(scrap) }.sumOf { it.amount }
        drops.forEach { it.remove() }
        player.respawn()
        yield(MENU_TICKS)
        expectEquals(7, loose + items.sumOf { contentsOf(it, scrap) }, "scrap after dying")
    }

    private fun wardrobesKeepTheirArmor() = SmokeTest("wardrobes keep their armor and refuse other items") {
        val player = TestPlayer.fresh()
        val boots = item(Material.DIAMOND_BOOTS)
        val dirt = item(Material.DIRT, 3)
        player.bukkit.inventory.setItem(0, boots)
        player.bukkit.inventory.setItem(1, dirt)
        InterfaceWardrobe(null, player.bukkit, player.bukkit).openMenu()
        yield(MENU_TICKS)
        player.shiftClick(player.ownSlot(0))
        player.shiftClick(player.ownSlot(1))
        yield(MENU_TICKS)
        expectEquals(0, player.count(boots), "boots outside the wardrobe")
        expectEquals(3, player.count(dirt), "dirt outside the wardrobe")

        player.leftClick(NEXT_PAGE_SLOT)
        yield(MENU_TICKS)
        player.bukkit.closeInventory()
        InterfaceWardrobe(null, player.bukkit, player.bukkit).openMenu()
        yield(MENU_TICKS)
        val slot = player.menu.contents.indexOfFirst { it != null && it.isSimilar(boots) }
        expect(slot >= 0) { "the boots are gone" }
        player.shiftClick(slot)
        yield(MENU_TICKS)
        player.bukkit.closeInventory()
        InterfaceWardrobe(null, player.bukkit, player.bukkit).openMenu()
        yield(MENU_TICKS)
        expectEquals(1, player.count(boots) + player.menu.contents.filterNotNull().count { it.isSimilar(boots) }, "boots")
    }

    private fun menusReturnTheirItemsOnce() = SmokeTest("menus return the items left in them once") {
        val player = TestPlayer.fresh()
        val block = player.bukkit.location.add(0.0, 5.0, 0.0).block
        block.type = Material.ENCHANTING_TABLE
        val sword = item(Material.DIAMOND_SWORD)
        val menus = listOf<(Player) -> MenuBase>(
            { MenuAnvil(it) }, { MenuCraftingTable(it) }, { MenuReforge(it) }, { MenuAuctionCreate(it) },
            { MenuEnchantingTable(it, block.state as EnchantingTable) },
        )
        for (create in menus) {
            player.reset()
            player.bukkit.inventory.setItem(0, sword)
            val menu = create(player.bukkit)
            menu.openMenu()
            yield(MENU_TICKS)
            player.shiftClick(player.ownSlot(0))
            yield(MENU_TICKS)
            val name = menu.javaClass.simpleName
            expectEquals(0, player.count(sword), "swords outside $name")
            player.bukkit.closeInventory()
            yield(MENU_TICKS)
            expectEquals(1, player.count(sword), "swords after closing $name")
        }
        block.type = Material.AIR
    }

    private fun sellingAsksBeforeTakingEnchantedItems() = SmokeTest("the sell menu takes coins, but not enchanted items or junk") {
        val player = TestPlayer.fresh()
        val coins = ItemService.generate(CustomItemType.ENCHANTED_COIN).asQuantity(3)
        val sword = item(Material.DIAMOND_SWORD).also { it.addUnsafeEnchantment(Enchantment.UNBREAKING, 1) }
        player.bukkit.inventory.setItem(0, coins)
        player.bukkit.inventory.setItem(1, sword)
        MenuDeposit(player.bukkit).openMenu()
        yield(MENU_TICKS)
        player.shiftClick(player.ownSlot(0))
        player.shiftClick(player.ownSlot(1))
        yield(MENU_TICKS)
        expectEquals(listOf(coins), player.menu.contents.filterNotNull(), "the items being sold")
        expectEquals(1, player.count(sword), "enchanted swords kept")
    }

    private fun compressorsNeverHoldItems() = SmokeTest("compressors let players pick up items, but never hold them") {
        val player = TestPlayer.fresh()
        val compressor = ItemService.generate(CustomItemType.SMALL_POCKET_COMPRESSOR)
        val iron = item(Material.IRON_INGOT, 5)
        player.bukkit.inventory.setItem(0, compressor)
        player.bukkit.inventory.setItem(1, iron)
        val held = player.bukkit.inventory.getItem(0)!!
        MenuCompressor(player.bukkit, held, ItemService.blueprint(held) as PocketCompressorBlueprint).openMenu()
        yield(MENU_TICKS)
        player.shiftClick(player.ownSlot(1))
        player.leftClick(player.ownSlot(0))
        yield(MENU_TICKS)
        expectEquals(5, player.bukkit.inventory.getItem(1)?.amount, "ingots after shift-clicking")
        expect(player.cursor.isEmpty) { "the compressor moved" }
        player.leftClick(player.ownSlot(1))
        player.leftClick(FIRST_SLOT)
        yield(MENU_TICKS)
        expectEquals(5, player.cursor.amount, "ingots on the cursor")
    }

    private fun enchantingTakesOneNormalClick() = SmokeTest("only a normal click enchants, once") {
        val player = TestPlayer.fresh()
        val block = player.bukkit.location.add(0.0, 5.0, 0.0).block
        block.type = Material.ENCHANTING_TABLE
        val efficiency = EnchantmentService.EFFICIENCY
        for (ingredient in (1..2).flatMap { efficiency.getRecipe(it)!!.ingredients })
            player.bukkit.inventory.addItem(ItemService.blueprint(ingredient).generate().asQuantity(ingredient.amount))
        MenuEnchantingTable(player.bukkit, block.state as EnchantingTable).openMenu()
        yield(MENU_TICKS)
        player.bukkit.setItemOnCursor(DynamicEnchantingScroll.getScrollWithEnchantment(efficiency).asQuantity(2))
        player.leftClick(SCROLL_SLOT)
        player.bukkit.setItemOnCursor(item(Material.DIAMOND_PICKAXE))
        player.leftClick(ENCHANTED_ITEM_SLOT)
        yield(MENU_TICKS)

        val level = { player.menu.getItem(ENCHANTED_ITEM_SLOT)?.getEnchantmentLevel(efficiency.enchantment) }
        player.doubleClick(ENCHANT_BUTTON_SLOT)
        player.shiftClick(ENCHANT_BUTTON_SLOT)
        yield(MENU_TICKS)
        expectEquals(0, level(), "the level after a double-click and a shift-click")
        player.leftClick(ENCHANT_BUTTON_SLOT)
        yield(MENU_TICKS)
        expectEquals(1, level(), "the level after a normal click")
        expectEquals(1, player.menu.getItem(SCROLL_SLOT)?.amount, "the scrolls left")
        block.type = Material.AIR
    }

    private fun tryToMove(player: TestPlayer) = listOf<() -> Unit>(
        { player.leftClick(player.ownSlot(0)) },
        { player.shiftClick(player.ownSlot(0)) },
        { player.dropFrom(player.ownSlot(0)) },
    )

    private fun openBackpack(player: TestPlayer) {
        val backpack = player.bukkit.inventory.getItem(0)!!
        MenuContainer(player.bukkit, ItemService.blueprint(backpack) as IItemContainer, backpack).openMenu()
    }

    private fun openTome(player: TestPlayer) {
        val tome = player.bukkit.inventory.getItem(0)!!
        MenuTomeModification(player.bukkit, ItemService.blueprint(tome) as TomeBlueprint, tome).openMenu()
    }

    /** How many of an item are inside the player's first backpack. */
    private fun stored(player: TestPlayer, item: ItemStack): Int =
        contentsOf(player.bukkit.inventory.getItem(0) ?: ItemStack.empty(), item)

    private fun contentsOf(backpack: ItemStack, item: ItemStack): Int {
        val container = ItemService.blueprint(backpack) as? IItemContainer ?: return 0
        return container.getStoredItems(backpack, false).filter { it.isSimilar(item) }.sumOf { it.amount }
    }

    private companion object {
        const val FIRST_SLOT = 0
        const val CRAFTING_GRID_SLOT = 10
        const val CRAFTING_RESULT_SLOT = 24
        const val SCROLL_SLOT = 10
        const val ENCHANTED_ITEM_SLOT = 13
        const val ENCHANT_BUTTON_SLOT = 16
        const val BACKPACK_FIRST_SLOT = 10
        const val NEXT_PAGE_SLOT = 53
        val DIAMONDS = ItemStack(Material.DIAMOND, 5)
    }
}
