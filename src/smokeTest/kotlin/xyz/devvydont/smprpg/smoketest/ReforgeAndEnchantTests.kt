package xyz.devvydont.smprpg.smoketest

import org.bukkit.Material
import org.bukkit.block.EnchantingTable
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.enchantments.CustomEnchantment
import xyz.devvydont.smprpg.enchantments.table.Enchanter
import xyz.devvydont.smprpg.enchantments.table.RuneType
import xyz.devvydont.smprpg.enchantments.table.TableSurroundings
import xyz.devvydont.smprpg.gui.enchantments.MenuEnchantingTable
import xyz.devvydont.smprpg.gui.items.MenuReforge
import xyz.devvydont.smprpg.items.ItemRarity
import xyz.devvydont.smprpg.items.blueprints.resources.scrolls.DynamicEnchantingScroll
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.services.EnchantmentService
import xyz.devvydont.smprpg.services.ItemService

/** Reforging and enchanting charge the right price once, and follow their rules. */
class ReforgeAndEnchantTests {

    fun all() = listOf(
        reforgingChargesOnce(),
        reforgingNeedsEnoughMoney(),
        onlyReforgeableItemsShowAPrice(),
        enchantingUsesTheLastScroll(),
        enchantingNeedsReagents(),
        pickingUpReagentsUpdatesTheButton(),
        oneForAllStaysAlone(),
        extraLevelsStopAtTheMaximum(),
        centerRuneCountsTwice(),
    )

    private val economy get() = SMPRPG.getService(EconomyService::class.java)

    private fun reforgingChargesOnce() = SmokeTest("reforging charges once and updates the button") {
        val player = TestPlayer.fresh()
        openReforge(player, balance = 100_000.0)
        yield(MENU_TICKS)
        val sword = player.menu.getItem(REFORGE_ITEM_SLOT)!!
        expectEquals(ItemRarity.COMMON, ItemService.blueprint(sword).getRarity(sword), "the sword's rarity")
        for (round in 1..2) {
            val before = economy.getMoney(player.bukkit)
            val reforge = reforgeOf(player)
            player.leftClick(REFORGE_BUTTON_SLOT)
            yield(MENU_TICKS)
            val cost = before - economy.getMoney(player.bukkit)
            expectEquals(COMMON_REFORGE_COST, cost, "the cost of reforge $round")
            expect(reforgeOf(player) != null && reforgeOf(player) != reforge) { "reforge $round didn't change the sword" }
            val lore = loreOf(player.menu.getItem(REFORGE_BUTTON_SLOT))
            expect("Previous reforge will be overwritten" in lore) { "the button wasn't updated after reforge $round" }
        }
    }

    private fun reforgingNeedsEnoughMoney() = SmokeTest("reforging needs enough money") {
        val player = TestPlayer.fresh()
        openReforge(player, balance = 1.0)
        yield(MENU_TICKS)
        player.leftClick(REFORGE_BUTTON_SLOT)
        yield(MENU_TICKS)
        expectEquals(1L, economy.getMoney(player.bukkit), "the balance")
        expectEquals(null, reforgeOf(player), "the sword's reforge")
    }

    /** Diamond swords have no attributes in this plugin, so a reforge couldn't change them. */
    private fun onlyReforgeableItemsShowAPrice() = SmokeTest("items that can't be reforged show no price") {
        val player = TestPlayer.fresh()
        openReforge(player, balance = 100_000.0, item = item(Material.DIAMOND_SWORD))
        yield(MENU_TICKS)
        expectEquals(Material.BARRIER, player.menu.getItem(REFORGE_BUTTON_SLOT)?.type, "the button")
        player.leftClick(REFORGE_BUTTON_SLOT)
        yield(MENU_TICKS)
        expectEquals(100_000L, economy.getMoney(player.bukkit), "the balance")
    }

    private fun enchantingUsesTheLastScroll() = SmokeTest("enchanting uses the last scroll and the reagents") {
        val player = TestPlayer.fresh()
        val efficiency = EnchantmentService.EFFICIENCY
        giveReagents(player, efficiency)
        openTable(player, efficiency, item(Material.DIAMOND_PICKAXE))
        yield(MENU_TICKS)
        player.leftClick(ENCHANT_BUTTON_SLOT)
        yield(MENU_TICKS)
        expectEquals(1, levelOf(player, efficiency), "the level")
        expect(player.menu.getItem(SCROLL_SLOT) == null) { "the scroll is still there" }
        expect(player.bukkit.inventory.isEmpty) { "some reagents are left" }
        expect(REAGENT_SLOTS.all { player.menu.getItem(it) == null }) { "the reagents are still shown" }
    }

    private fun enchantingNeedsReagents() = SmokeTest("enchanting without reagents changes nothing") {
        val player = TestPlayer.fresh()
        openTable(player, EnchantmentService.EFFICIENCY, item(Material.DIAMOND_PICKAXE))
        yield(MENU_TICKS)
        player.leftClick(ENCHANT_BUTTON_SLOT)
        yield(MENU_TICKS)
        expectEquals(0, levelOf(player, EnchantmentService.EFFICIENCY), "the level")
        expectEquals(1, player.menu.getItem(SCROLL_SLOT)?.amount, "the scrolls")
    }

    private fun pickingUpReagentsUpdatesTheButton() = SmokeTest("picking up reagents updates the enchant button") {
        val player = TestPlayer.fresh()
        openTable(player, EnchantmentService.EFFICIENCY, item(Material.DIAMOND_PICKAXE))
        yield(MENU_TICKS)
        giveReagents(player, EnchantmentService.EFFICIENCY)
        player.tick()
        yield(MENU_TICKS)
        expectEquals(Material.ENCHANTED_BOOK, player.menu.getItem(ENCHANT_BUTTON_SLOT)?.type, "the button")
    }

    private fun oneForAllStaysAlone() = SmokeTest("One For All can't be combined with other enchantments") {
        val player = TestPlayer.fresh()
        val oneForAll = EnchantmentService.ONE_FOR_ALL
        val other = EnchantmentService.SMITE
        for ((existing, added) in listOf(other to oneForAll, oneForAll to other)) {
            player.reset()
            val sword = item(Material.DIAMOND_SWORD).also { it.addUnsafeEnchantment(existing.enchantment, 1) }
            openTable(player, added, sword)
            yield(MENU_TICKS)
            val lore = loreOf(player.menu.getItem(ENCHANT_BUTTON_SLOT))
            expect("not compatible with any other enchantments" in lore) { "adding ${added.id} to ${existing.id} says: $lore" }
        }
    }

    private fun extraLevelsStopAtTheMaximum() = SmokeTest("extra levels can reach the maximum level, but not pass it") {
        val player = TestPlayer.fresh()
        val efficiency = EnchantmentService.EFFICIENCY
        val maximum = efficiency.maxLevel
        // Enough runes to remove every cost and make both chances certain, which a real table can't have.
        val runes = List(ALWAYS) { RuneType.FORTUITY } + List(ALWAYS) { RuneType.AMBITION } + List(ALWAYS) { RuneType.MEMORIZATION }
        val enchanter = Enchanter(player.bukkit, player.bukkit.location.block, TableSurroundings(shelfPower = 0, runes))
        for (level in listOf(maximum - 2, maximum - 1)) {
            player.reset()
            val pickaxe = item(Material.IRON_PICKAXE).also { it.addUnsafeEnchantment(efficiency.enchantment, level) }
            val scroll = DynamicEnchantingScroll.getScrollWithEnchantment(efficiency)
            giveReagents(player, efficiency, level + 1)
            expect(enchanter.enchant(pickaxe, scroll)) { "level $level wasn't enchanted: ${enchanter.check(pickaxe, scroll)}" }
            expectEquals(maximum, pickaxe.getEnchantmentLevel(efficiency.enchantment), "the level after enchanting level $level")
            expectEquals(1, scroll.amount, "the scrolls")
        }
    }

    private fun centerRuneCountsTwice() = SmokeTest("the rune below the table counts twice, except Divinity") {
        fun centered(rune: RuneType) = TableSurroundings(shelfPower = 0, List(9) { if (it == TableSurroundings.CENTER_RUNE) rune else null })
        expectEquals(16, centered(RuneType.INSIGHT).bonuses.magicProficiency, "the proficiency from Insight")
        expectEquals(1, centered(RuneType.DIVINITY).bonuses.divinity, "the runes of Divinity")
    }

    private fun openReforge(player: TestPlayer, balance: Double, item: ItemStack = item(Material.IRON_SWORD)) {
        economy.setMoney(player.bukkit, balance)
        MenuReforge(player.bukkit).openMenu()
        player.bukkit.setItemOnCursor(item)
        player.leftClick(REFORGE_ITEM_SLOT)
    }

    private fun openTable(player: TestPlayer, enchantment: CustomEnchantment, item: ItemStack) {
        val block = player.bukkit.location.add(0.0, 5.0, 0.0).block
        block.type = Material.ENCHANTING_TABLE
        MenuEnchantingTable(player.bukkit, block.state as EnchantingTable).openMenu()
        block.type = Material.AIR
        player.bukkit.setItemOnCursor(DynamicEnchantingScroll.getScrollWithEnchantment(enchantment))
        player.leftClick(SCROLL_SLOT)
        player.bukkit.setItemOnCursor(item)
        player.leftClick(ENCHANTED_ITEM_SLOT)
    }

    private fun giveReagents(player: TestPlayer, enchantment: CustomEnchantment, level: Int = 1) {
        for (ingredient in enchantment.getRecipe(level)!!.ingredients)
            player.bukkit.inventory.addItem(ItemService.blueprint(ingredient).generate().asQuantity(ingredient.amount))
    }

    private fun levelOf(player: TestPlayer, enchantment: CustomEnchantment) =
        player.menu.getItem(ENCHANTED_ITEM_SLOT)?.getEnchantmentLevel(enchantment.enchantment)

    private fun reforgeOf(player: TestPlayer) = player.menu.getItem(REFORGE_ITEM_SLOT)?.let { ItemService.blueprint(it).getReforgeType(it) }

    private companion object {
        const val REFORGE_ITEM_SLOT = 13
        const val REFORGE_BUTTON_SLOT = 15
        const val COMMON_REFORGE_COST = 250L
        const val SCROLL_SLOT = 10
        const val ENCHANTED_ITEM_SLOT = 13
        const val ENCHANT_BUTTON_SLOT = 16
        const val ALWAYS = 400
        val REAGENT_SLOTS = listOf(30, 31, 32, 39, 40, 41)
    }
}
