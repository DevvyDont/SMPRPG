package xyz.devvydont.smprpg.gui.enchantments

import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.CustomModelData
import io.papermc.paper.event.player.PlayerInventorySlotChangeEvent
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.block.EnchantingTable
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.enchantments.table.EnchantCheck
import xyz.devvydont.smprpg.enchantments.table.Enchanter
import xyz.devvydont.smprpg.enchantments.table.RuneType
import xyz.devvydont.smprpg.enchantments.table.TableBonuses
import xyz.devvydont.smprpg.enchantments.table.TableSurroundings
import xyz.devvydont.smprpg.gui.InterfaceUtil.getNamedItemWithDescription
import xyz.devvydont.smprpg.gui.base.IRecipeDependentMenu
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.items.blueprints.resources.scrolls.DynamicEnchantingScroll
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.formatting.Symbols
import xyz.devvydont.smprpg.util.formatting.TooltipStyle

/** Lets a player enchant an item with a scroll and reagents. [Enchanter] has the rules. */
class MenuEnchantingTable(owner: Player, table: EnchantingTable) : MenuBase(owner, ROWS), IRecipeDependentMenu {
    private val surroundings = TableSurroundings.scan(table.block)
    private val enchanter = Enchanter(owner, table.block, surroundings)

    init {
        this.sounds.setMenuOpen(Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1f)
        this.sounds.setMenuClose(Sound.BLOCK_AMETHYST_BLOCK_RESONATE, 1f, 1f)
    }

    override val itemSlots = listOf(ITEM_SLOT, SCROLL_SLOT)

    override fun canPlace(slotIndex: Int, item: ItemStack): Boolean =
        (slotIndex == SCROLL_SLOT) == (ItemService.blueprint(item) is DynamicEnchantingScroll)

    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        event.titleOverride(
            ComponentUtils.merge(
                ComponentUtils.create(Symbols.OFFSET_NEG_1 + Symbols.ENCHANTING_MENU, NamedTextColor.WHITE),
                ComponentUtils.create(
                    Symbols.OVERLAY_BG_OFFSET_STANDARD + Symbols.OFFSET_NEG_8 + Symbols.OFFSET_NEG_3 + "Enchant",
                    Symbols.INVENTORY_TITLE_COLOR
                )
            )
        )
        setMaxStackSize(MAX_STACK_SIZE)
        setBorderFull()
        itemSlots.forEach(::clearSlot)
        setSlot(BOOKSHELF_SLOT, createBookshelfInfo())
        showRunes()
        refresh()
    }

    override fun handleItemsChanged() = refresh()

    /** Reagents come from the player's own inventory, so picking some up can make the enchantment possible. */
    @EventHandler
    @Suppress("unused")
    private fun onPlayerInventoryChange(event: PlayerInventorySlotChangeEvent) {
        if (event.player == player)
            refresh()
    }

    private fun refresh() {
        val check = enchanter.check(getItem(ITEM_SLOT), getItem(SCROLL_SLOT))
        showReagents(check)
        setButton(ACTION_SLOT, createEnchantButton(check)) { event ->
            // Clicking fast also sends double-clicks, which must not use up another scroll.
            if (event.click.isLeftClick && !event.click.isShiftClick && event.click != ClickType.DOUBLE_CLICK)
                enchant()
        }
    }

    private fun enchant() {
        enchanter.enchant(getItem(ITEM_SLOT), getItem(SCROLL_SLOT))
        refresh()
    }

    private fun showReagents(check: EnchantCheck) {
        val reagents = when (check) {
            is EnchantCheck.Ready -> check.reagents
            is EnchantCheck.MissingReagents -> check.reagents
            else -> emptyList()
        }
        check(reagents.size <= REAGENT_SLOTS.size) { "Enchanting recipes can't have more than ${REAGENT_SLOTS.size} ingredients." }
        REAGENT_SLOTS.forEach(::clearSlot)
        for ((slot, reagent) in REAGENT_SLOTS.zip(reagents))
            setSlot(slot, reagent)
    }

    private fun createEnchantButton(check: EnchantCheck): ItemStack = when (check) {
        EnchantCheck.MissingItem -> button(Material.BOOK, ComponentUtils.create("Input an item to enchant.", NamedTextColor.GRAY))
        EnchantCheck.MissingScroll -> refusal("You need a Scroll of Imbuement to enchant!")
        EnchantCheck.OneForAllConflict -> button(
            Material.BARRIER,
            ComponentUtils.merge(
                ComponentUtils.gradient("One For All", NamedTextColor.DARK_PURPLE, ONE_FOR_ALL_RED),
                ComponentUtils.create(" is not compatible with any other enchantments!", NamedTextColor.RED)
            )
        )
        EnchantCheck.Conflict -> refusal("This enchantment conflicts with one or more enchantments!")
        EnchantCheck.WrongItem -> refusal("This enchantment cannot be applied to this item!")
        EnchantCheck.MaxLevel -> button(
            Material.BARRIER,
            ComponentUtils.create("This enchantment has already reached its maximum potential!", NamedTextColor.GOLD)
        )
        EnchantCheck.MissingRecipe -> refusal("This is a missing recipe! Contact a developer to let them know.")
        is EnchantCheck.MagicLevelTooLow -> refusal(
            "Your magic level is not high enough to apply this enchantment!",
            "Required level: ${check.required}"
        )
        is EnchantCheck.ShelfPowerTooLow -> refusal(
            "Your bookshelf power is not high enough to apply this enchantment!",
            "Required level: ${check.required}"
        )
        is EnchantCheck.MissingDivinity -> createDivinityRefusal(check.present)
        is EnchantCheck.MissingReagents -> refusal("This enchantment is missing reagents!")
        is EnchantCheck.Ready -> button(
            Material.ENCHANTED_BOOK,
            ComponentUtils.create("Click to enchant this item!", NamedTextColor.GRAY)
        ).also { it.editMeta { meta -> meta.setEnchantmentGlintOverride(true) } }
    }

    private fun createDivinityRefusal(present: Int): ItemStack = button(
        Material.BARRIER,
        ComponentUtils.merge(
            ComponentUtils.create("You do not have enough ", NamedTextColor.RED),
            ComponentUtils.create("Runes of Divinity", NamedTextColor.DARK_PURPLE),
            ComponentUtils.create(" to apply this blessing!", NamedTextColor.RED)
        ),
        ComponentUtils.merge(
            ComponentUtils.create("You have: ", NamedTextColor.RED),
            ComponentUtils.create(present, NamedTextColor.DARK_AQUA),
            ComponentUtils.create("/", NamedTextColor.GRAY),
            ComponentUtils.create(TableBonuses.DIVINITY_FOR_BLESSINGS, NamedTextColor.AQUA)
        )
    )

    private fun refusal(vararg lines: String): ItemStack =
        button(Material.BARRIER, *lines.map { ComponentUtils.create(it, NamedTextColor.RED) }.toTypedArray())

    private fun button(material: Material, vararg description: Component): ItemStack = getNamedItemWithDescription(
        material,
        ComponentUtils.create("Enchant Item", NamedTextColor.DARK_AQUA),
        listOf(ComponentUtils.EMPTY, *description)
    )

    private fun createBookshelfInfo(): ItemStack = getNamedItemWithDescription(
        Material.BOOKSHELF,
        ComponentUtils.create("Bookshelf Power", NamedTextColor.GOLD),
        ComponentUtils.EMPTY,
        ComponentUtils.create("Bookshelf Power increases the maximum potential", NamedTextColor.WHITE),
        ComponentUtils.create("for enchantments from this table. Each Bookshelf", NamedTextColor.WHITE),
        ComponentUtils.create("grants 1 Bookshelf Power.", NamedTextColor.WHITE),
        ComponentUtils.EMPTY,
        ComponentUtils.merge(
            ComponentUtils.create("This Enchanting Table currently has ", NamedTextColor.GRAY),
            ComponentUtils.create(surroundings.shelfPower, NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD),
            ComponentUtils.create(" Bookshelf Power.", NamedTextColor.GRAY)
        )
    ).also { it.setData(DataComponentTypes.TOOLTIP_STYLE, TooltipStyle.INFO.key) }

    private fun showRunes() {
        surroundings.runes.forEachIndexed { index, rune ->
            if (rune != null)
                setSlot(RUNE_SLOTS[index], createRuneIcon(rune, glows = index == TableSurroundings.CENTER_RUNE))
        }
    }

    private fun createRuneIcon(rune: RuneType, glows: Boolean): ItemStack {
        val icon = ItemService.generate(rune.item)
        val model = icon.getData(DataComponentTypes.CUSTOM_MODEL_DATA)!!.strings().first()
        icon.setData(DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData().addString(model + MENU_MODEL_SUFFIX))
        if (glows)
            icon.editMeta { it.setEnchantmentGlintOverride(true) }
        return icon
    }

    private companion object {
        const val ROWS = 5
        const val ITEM_SLOT = 13
        const val SCROLL_SLOT = 10
        const val ACTION_SLOT = 16
        const val BOOKSHELF_SLOT = 44
        val REAGENT_SLOTS = listOf(30, 31, 32, 39, 40, 41)
        val RUNE_SLOTS = listOf(18, 19, 20, 27, 28, 29, 36, 37, 38)

        const val MAX_STACK_SIZE = 100
        const val MENU_MODEL_SUFFIX = "_ui"
        val ONE_FOR_ALL_RED: TextColor = TextColor.color(255, 0, 0)
    }
}
