package xyz.devvydont.smprpg.gui.economy

import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.gui.items.ValuableItemWarning
import xyz.devvydont.smprpg.items.blueprints.equipment.WalletBlueprint
import xyz.devvydont.smprpg.items.interfaces.ISellable
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.services.EconomyService.Companion.formatMoney
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

class MenuDeposit(owner: Player) : MenuBase(owner, 5) {
    private val itemService: ItemService = SMPRPG.getService(ItemService::class.java)
    private val economyService: EconomyService = SMPRPG.getService(EconomyService::class.java)

    override val itemSlots = 0..<inventorySize

    override fun canPlace(slotIndex: Int, item: ItemStack): Boolean {
        val blueprint = ItemService.blueprint(item)
        return blueprint is WalletBlueprint || (blueprint is ISellable && blueprint.getWorth(item) > 0)
    }

    override fun canShiftClick(item: ItemStack): Boolean = !ValuableItemWarning.warn(player, item, "sell")

    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        // Prepare the inventory
        event.titleOverride(ComponentUtils.create("Sell Items", NamedTextColor.BLACK))
        this.setMaxStackSize(100)

        // Render the UI
        this.clear()
    }

    override fun handleItemsOnClose() {
        // Work out how much was deposited.
        var quantitySold = 0
        var amountToCredit = 0L
        for (depositedItem in this.items) {
            if (depositedItem == null) {
                continue
            }

            val itemBlueprint = this.itemService.getBlueprint(depositedItem)

            if (itemBlueprint is WalletBlueprint) {
                amountToCredit += itemBlueprint.getBalance(depositedItem)
                quantitySold++
                itemBlueprint.setBalance(depositedItem, 0)
                itemBlueprint.updateItemData(depositedItem)
                giveItemToPlayer(depositedItem)
                continue
            }

            // A full stack of the most valuable coins is worth more than an Int can hold.
            val worth = if (itemBlueprint is ISellable) itemBlueprint.getWorth(depositedItem.asOne()).toLong() * depositedItem.amount else 0L
            if (worth <= 0) {
                giveItemToPlayer(depositedItem)
                continue
            }

            quantitySold += depositedItem.amount
            amountToCredit += worth
            depositedItem.amount = 0
        }

        // Ignore if nothing was deposited.
        if (amountToCredit <= 0) {
            return
        }

        this.economyService.addMoney(this.player, amountToCredit.toDouble())
        this.player.sendMessage(
            ComponentUtils.success(
                ComponentUtils.merge(
                    ComponentUtils.create("You sold ", NamedTextColor.GREEN),
                    ComponentUtils.create(quantitySold.toString(), NamedTextColor.AQUA),
                    ComponentUtils.create(" items totaling ", NamedTextColor.GREEN),
                    ComponentUtils.create(formatMoney(amountToCredit), NamedTextColor.GOLD),
                    ComponentUtils.create("! Your balance is now ", NamedTextColor.GREEN),
                    ComponentUtils.create(this.economyService.formatMoney(this.player), NamedTextColor.GOLD)
                )
            )
        )
        this.sounds.playActionConfirm()
    }
}
