package xyz.devvydont.smprpg.smoketest

import net.kyori.adventure.text.serializer.plain.PlainTextComponentSerializer
import org.bukkit.Material
import org.bukkit.block.EnchantingTable
import org.bukkit.entity.Item
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.fishing.gui.FishingPoolViewerMenu
import xyz.devvydont.smprpg.fishing.loot.FishingLootType
import xyz.devvydont.smprpg.gui.MenuReforgeBrowser
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.gui.crafting.MenuCraftingTable
import xyz.devvydont.smprpg.gui.economy.MenuDeposit
import xyz.devvydont.smprpg.gui.enchantments.EnchantmentMenu
import xyz.devvydont.smprpg.gui.enchantments.MenuEnchantingTable
import xyz.devvydont.smprpg.gui.items.MenuContainer
import xyz.devvydont.smprpg.gui.items.MenuItemBrowser
import xyz.devvydont.smprpg.gui.items.MenuRecipeViewer
import xyz.devvydont.smprpg.gui.player.InterfaceWardrobe
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.items.blueprints.resources.scrolls.DynamicEnchantingScroll
import xyz.devvydont.smprpg.items.interfaces.IItemContainer
import xyz.devvydont.smprpg.market.gui.auction.MenuAuctionBrowser
import xyz.devvydont.smprpg.market.gui.auction.MenuAuctionCreate
import xyz.devvydont.smprpg.market.gui.auction.MenuAuctionManage
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.services.EnchantmentService
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.services.RecipeService

/** Menus must never create items, and must never lose them. */
class MenuTests {

    fun all() = listOf(
        doubleClickingDoesNotCopyTheCraftingResult(),
        draggingInTheCraftingGridStillWorks(),
        draggingIntoProtectedSlotsIsBlocked(),
        shiftClickingScrollsDoesNotCopyThem(),
        depositingExpensiveCoinsPaysInFull(),
        backpacksCannotHoldThemselves(),
        auctionItemsStayWithThePlayerDuringTheDialog(),
        dyingWithAnOpenMenuDropsItsItems(),
        listsTurnTheirPages(),
        recipesTurnTheirPages(),
    )

    private fun doubleClickingDoesNotCopyTheCraftingResult() = SmokeTest("double-clicking doesn't copy the crafting result") {
        val player = TestPlayer.fresh()
        MenuCraftingTable(player.bukkit).openMenu()
        yield(MENU_TICKS)
        player.bukkit.setItemOnCursor(item(Material.OAK_LOG, 2))
        player.leftClick(CRAFTING_GRID_SLOT)
        yield(MENU_TICKS)
        player.leftClick(CRAFTING_RESULT_SLOT)
        yield(MENU_TICKS)
        expectEquals(Material.OAK_PLANKS, player.cursor.type, "the crafted item")
        expectEquals(4, player.cursor.amount, "planks from one craft")

        repeat(3) {
            player.doubleClick(player.ownSlot(0))
            yield(MENU_TICKS)
        }
        expectEquals(4, player.cursor.amount, "planks after double-clicking")
    }

    private fun draggingInTheCraftingGridStillWorks() = SmokeTest("dragging in the crafting grid still works") {
        val player = TestPlayer.fresh()
        MenuCraftingTable(player.bukkit).openMenu()
        yield(MENU_TICKS)
        player.bukkit.setItemOnCursor(item(Material.OAK_LOG, 4))
        player.drag(CRAFTING_GRID_SLOT, CRAFTING_GRID_SLOT + 1)
        yield(MENU_TICKS)
        expectEquals(2, player.menu.getItem(CRAFTING_GRID_SLOT)?.amount, "logs in the first slot")
        expectEquals(2, player.menu.getItem(CRAFTING_GRID_SLOT + 1)?.amount, "logs in the second slot")
    }

    private fun draggingIntoProtectedSlotsIsBlocked() = SmokeTest("dragging into protected slots is blocked") {
        val player = TestPlayer.fresh()
        val menus = listOf<(TestPlayer) -> MenuBase>({ MenuCraftingTable(it.bukkit) }, { InterfaceWardrobe(null, it.bukkit, it.bukkit) })
        for (create in menus) {
            player.reset()
            val menu = create(player)
            menu.openMenu()
            yield(MENU_TICKS)
            for (slot in PROTECTED_SLOTS)
                player.menu.setItem(slot, null)
            player.bukkit.setItemOnCursor(item(Material.IRON_INGOT, PROTECTED_SLOTS.size))
            player.drag(*PROTECTED_SLOTS)
            yield(MENU_TICKS)
            expectEquals(PROTECTED_SLOTS.size, player.cursor.amount, "ingots on the cursor in ${menu.javaClass.simpleName}")
        }
    }

    private fun shiftClickingScrollsDoesNotCopyThem() = SmokeTest("shift-clicking scrolls doesn't copy them") {
        val player = TestPlayer.fresh()
        val block = player.bukkit.location.add(0.0, 5.0, 0.0).block
        block.type = Material.ENCHANTING_TABLE
        MenuEnchantingTable(player.bukkit, block.state as EnchantingTable).openMenu()
        yield(MENU_TICKS)

        val scroll = DynamicEnchantingScroll.getScrollWithEnchantment(EnchantmentService.CUSTOM_ENCHANTMENTS.first())
        val alreadyInTable = scroll.maxStackSize - 1
        player.menu.setItem(SCROLL_SLOT, scroll.asQuantity(alreadyInTable))
        player.bukkit.inventory.setItem(0, scroll.asQuantity(10.coerceAtMost(scroll.maxStackSize)))
        val total = player.count(scroll) + (player.menu.getItem(SCROLL_SLOT)?.amount ?: 0)
        player.shiftClick(player.ownSlot(0))
        yield(MENU_TICKS)
        expectEquals(total, player.count(scroll) + (player.menu.getItem(SCROLL_SLOT)?.amount ?: 0), "the number of scrolls")
        expectEquals(scroll.maxStackSize, player.menu.getItem(SCROLL_SLOT)?.amount, "scrolls in the table")
        block.type = Material.AIR
    }

    private fun depositingExpensiveCoinsPaysInFull() = SmokeTest("depositing expensive coins pays in full") {
        val player = TestPlayer.fresh()
        val economy = SMPRPG.getService(EconomyService::class.java)
        economy.setMoney(player.bukkit, 0.0)
        val coins = ItemService.generate(CustomItemType.ENCHANTED_COIN).asQuantity(64)
        MenuDeposit(player.bukkit).openMenu()
        yield(MENU_TICKS)
        player.menu.setItem(player.menu.firstEmpty(), coins)
        player.bukkit.closeInventory()
        yield(MENU_TICKS)
        expectEquals(6_400_000_000L, economy.getMoney(player.bukkit), "the balance")
    }

    private fun backpacksCannotHoldThemselves() = SmokeTest("a backpack can't be swapped into itself") {
        val player = TestPlayer.fresh()
        val backpack = ItemService.generate(CustomItemType.SMALL_BACKPACK)
        player.bukkit.inventory.setItemInOffHand(backpack)
        val blueprint = ItemService.blueprint(backpack) as IItemContainer
        MenuContainer(player.bukkit, blueprint, player.bukkit.inventory.itemInOffHand).openMenu()
        yield(MENU_TICKS)
        val slot = player.menu.firstEmpty()
        player.offhandSwap(slot)
        yield(MENU_TICKS)
        expect(player.menu.getItem(slot) == null) { "the backpack went inside itself" }
    }

    private fun auctionItemsStayWithThePlayerDuringTheDialog() = SmokeTest("auction items stay with the player during the dialog") {
        val player = TestPlayer.fresh()
        MenuAuctionCreate(player.bukkit).openMenu()
        yield(MENU_TICKS)
        val diamonds = item(Material.DIAMOND, 5)
        player.menu.setItem(AUCTION_ITEM_SLOT, diamonds)
        player.leftClick(AUCTION_SETTINGS_SLOT)
        yield(MENU_TICKS)
        expectEquals(5, player.count(diamonds), "diamonds held while the dialog is open")
    }

    private fun dyingWithAnOpenMenuDropsItsItems() = SmokeTest("dying with an open menu drops its items") {
        val player = TestPlayer.fresh()
        MenuCraftingTable(player.bukkit).openMenu()
        yield(MENU_TICKS)
        player.menu.setItem(CRAFTING_GRID_SLOT, item(Material.NETHERITE_SCRAP, 3))
        player.bukkit.health = 0.0
        yield(MENU_TICKS)
        val dropped = player.bukkit.getNearbyEntities(5.0, 5.0, 5.0).filterIsInstance<Item>()
            .filter { it.itemStack.type == Material.NETHERITE_SCRAP }
            .sumOf { it.itemStack.amount }
        player.bukkit.spigot().respawn()
        yield(MENU_TICKS)
        expectEquals(3, dropped + player.bukkit.inventory.all(Material.NETHERITE_SCRAP).values.sumOf { it.amount }, "the items kept or dropped")
    }

    private fun listsTurnTheirPages() = SmokeTest("lists show numbered pages and turn them") {
        val player = TestPlayer.fresh()
        val menus = listOf(
            MenuItemBrowser(null, player.bukkit), EnchantmentMenu(player.bukkit), MenuReforgeBrowser(player.bukkit),
            FishingPoolViewerMenu(player.bukkit, null, FishingLootType.FISH),
        )
        for (menu in menus) {
            menu.openMenu()
            yield(MENU_TICKS)
            val name = menu.javaClass.simpleName
            val firstPage = player.menu.getItem(FIRST_CONTENT_SLOT)
            val label = plainName(player.menu.getItem(NEXT_PAGE_SLOT)!!)
            expect(label.startsWith("Next Page -> (1/")) { "the next page button in $name says $label" }

            player.leftClick(PREVIOUS_PAGE_SLOT)
            yield(MENU_TICKS)
            val lastPage = player.menu.getItem(FIRST_CONTENT_SLOT)
            expect(lastPage != null && lastPage != firstPage) { "the last page of $name shows $lastPage" }
            player.leftClick(NEXT_PAGE_SLOT)
            yield(MENU_TICKS)
            expectEquals(firstPage, player.menu.getItem(FIRST_CONTENT_SLOT), "the first item in $name after going back")
        }

        for (menu in listOf(MenuAuctionBrowser(player.bukkit), MenuAuctionManage(player.bukkit))) {
            menu.openMenu()
            yield(MENU_TICKS)
            expectEquals(Material.BARRIER, player.menu.getItem(EXIT_SLOT)?.type, "the last button that ${menu.javaClass.simpleName} draws")
        }
    }

    private fun recipesTurnTheirPages() = SmokeTest("the recipe viewer shows one recipe per page") {
        val player = TestPlayer.fresh()
        val sticks = item(Material.STICK)
        val recipes = RecipeService.getRecipesFor(sticks)
        expect(recipes.size > 1) { "sticks need more than one recipe for this check" }
        MenuRecipeViewer(player.bukkit, MenuItemBrowser(null, player.bukkit), recipes, sticks).openMenu()
        yield(MENU_TICKS)
        for (page in 1..2) {
            val label = plainName(player.menu.getItem(NEXT_RECIPE_SLOT)!!)
            expectEquals("Next Page -> ($page/${recipes.size})", label, "the next page button")
            player.leftClick(NEXT_RECIPE_SLOT)
            yield(MENU_TICKS)
        }
    }

    private companion object {
        const val FIRST_CONTENT_SLOT = 10
        const val PREVIOUS_PAGE_SLOT = 45
        const val NEXT_PAGE_SLOT = 53
        const val EXIT_SLOT = 49
        const val NEXT_RECIPE_SLOT = 48
        const val CRAFTING_GRID_SLOT = 10
        const val CRAFTING_RESULT_SLOT = 24
        const val SCROLL_SLOT = 10
        const val AUCTION_ITEM_SLOT = 13
        const val AUCTION_SETTINGS_SLOT = 29

        /** More than one, because the server treats a drag over a single slot as a normal click. */
        val PROTECTED_SLOTS = intArrayOf(0, 1)
    }
}

/** Long enough for menus to open and for the updates they schedule after a click. */
const val MENU_TICKS = 5L

/** An item as it looks once the plugin has processed it, so that it stacks with items from players. */
fun item(material: Material, amount: Int = 1): ItemStack = ItemService.generate(material).asQuantity(amount)

fun plainName(item: ItemStack): String = PlainTextComponentSerializer.plainText().serialize(item.effectiveName())

fun loreOf(item: ItemStack?): String = item?.lore().orEmpty().joinToString(" | ") { PlainTextComponentSerializer.plainText().serialize(it) }
