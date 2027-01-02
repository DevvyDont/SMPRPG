package xyz.devvydont.smprpg.gui.items

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.gui.InterfaceUtil.getNamedItemWithDescription
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.reforge.Reforging
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.services.EconomyService.Companion.formatMoney
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.formatting.Symbols

/** Lets a player pay to roll a random reforge. [Reforging] has the rules. */
class MenuReforge(player: Player) : MenuBase(player, ROWS) {

    override val itemSlots = listOf(INPUT_SLOT)

    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        super.handleInventoryOpened(event)
        setBorderFull()
        clearSlot(INPUT_SLOT)
        refreshButton()
        event.titleOverride(
            ComponentUtils.merge(
                ComponentUtils.create("Tool Reforging", Symbols.INVENTORY_TITLE_COLOR),
                ComponentUtils.create(
                    Symbols.OFFSET_NEG_64 + Symbols.OFFSET_NEG_8 + Symbols.OFFSET_NEG_3 + Symbols.REFORGE_BACKGROUND,
                    NamedTextColor.WHITE
                )
            )
        )
    }

    override fun handleItemsChanged() = refreshButton()

    private fun refreshButton() {
        setButton(BUTTON_SLOT, createButton(getItem(INPUT_SLOT))) { event ->
            if (event.action == InventoryAction.PICKUP_ALL)
                reforge()
        }
    }

    private fun reforge() {
        val item = getItem(INPUT_SLOT) ?: return
        val sound = if (Reforging.reforge(player, item)) Sound.BLOCK_ANVIL_USE else Sound.ENTITY_VILLAGER_NO
        val soundOrigin = player.location.add(player.location.direction.normalize().multiply(SOUND_DISTANCE))
        player.world.playSound(soundOrigin, sound, .5f, .75f)
        refreshButton()
    }

    private fun createButton(item: ItemStack?): ItemStack {
        if (item == null || item.isEmpty)
            return hiddenButton(ComponentUtils.create("Input an item to reforge!", NamedTextColor.WHITE))

        val offer = Reforging.offerFor(item)
            ?: return button(Material.BARRIER, ComponentUtils.create("This item cannot be reforged!", NamedTextColor.RED))

        val balance = SMPRPG.getService(EconomyService::class.java).getMoney(player)
        val canAfford = balance >= offer.cost
        val description = buildList {
            add(ComponentUtils.create("Click to reforge this item!", NamedTextColor.GRAY))
            add(ComponentUtils.EMPTY)
            add(amountLine("Cost: ", offer.cost))
            add(amountLine("Your balance: ", balance))
            if (!canAfford)
                add(ComponentUtils.create("Insufficient funds! You cannot afford this!", NamedTextColor.RED))
            if (ItemService.blueprint(item).isReforged(item)) {
                add(ComponentUtils.EMPTY)
                add(ComponentUtils.create("NOTE: Previous reforge will be overwritten!", NamedTextColor.RED))
            }
        }
        return hiddenButton(*description.toTypedArray()).also {
            if (canAfford)
                it.editMeta { meta -> meta.setEnchantmentGlintOverride(true) }
        }
    }

    /** The menu's background already draws an anvil here, so the button itself is invisible. */
    private fun hiddenButton(vararg description: Component): ItemStack =
        button(Material.BLACK_STAINED_GLASS_PANE, *description).also(::markItemNoRender)

    private fun button(material: Material, vararg description: Component): ItemStack = getNamedItemWithDescription(
        material,
        ComponentUtils.create("Roll Random Reforge!", NamedTextColor.GOLD),
        listOf(ComponentUtils.EMPTY, *description)
    )

    private fun amountLine(label: String, amount: Long): Component =
        ComponentUtils.create(label).append(ComponentUtils.create(formatMoney(amount), NamedTextColor.GOLD))

    private companion object {
        const val ROWS = 3
        const val INPUT_SLOT = 13
        const val BUTTON_SLOT = 15
        const val SOUND_DISTANCE = 2
    }
}
