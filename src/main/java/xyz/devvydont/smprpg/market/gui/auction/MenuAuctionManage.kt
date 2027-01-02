package xyz.devvydont.smprpg.market.gui.auction

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.gui.base.Pager
import xyz.devvydont.smprpg.market.MarketConstants
import xyz.devvydont.smprpg.market.MarketService
import xyz.devvydont.smprpg.market.auction.Auction
import xyz.devvydont.smprpg.market.auction.AuctionType
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

/**
 * Displays a player's own active auctions with management options.
 */
class MenuAuctionManage(
    player: Player,
    parentMenu: MenuBase? = null
) : MenuBase(player, ROWS, parentMenu) {

    private val pager = Pager(contentSlots.size)
    private var auctions: List<Auction> = emptyList()

    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        event.titleOverride(Component.text("Your Auctions"))
        refreshAuctions()
        render()
    }

    private fun refreshAuctions() {
        val auctionManager = SMPRPG.getService(MarketService::class.java).auctionManager
        auctions = auctionManager.getActiveAuctionsByPlayer(player.uniqueId.toString())
            .sortedByDescending { it.createdAt }
    }

    private fun render() {
        clear()
        setBorderEdge()

        // Header info
        val headerItem = createNamedItem(
            Material.PAPER,
            ComponentUtils.merge(
                ComponentUtils.create("Active: ", NamedTextColor.GRAY),
                ComponentUtils.create("${auctions.size}/${MarketConstants.AUCTION_MAX_ACTIVE_PER_PLAYER}", NamedTextColor.GOLD)
            )
        )
        setSlot(4, headerItem)

        // Display auctions
        showPage(pager, auctions, this::render) { slot, auction ->
            val displayItem = auction.getItemStack()
            val meta = displayItem.itemMeta

            val lore = meta.lore()?.toMutableList() ?: mutableListOf()
            lore.add(ComponentUtils.EMPTY)

            if (auction.type == AuctionType.BUY_IT_NOW) {
                lore.add(ComponentUtils.merge(
                    ComponentUtils.create("Price: ", NamedTextColor.GRAY),
                    ComponentUtils.create(EconomyService.formatMoney(auction.startingPrice), NamedTextColor.GOLD)
                ))
                lore.add(ComponentUtils.create("[BIN]", NamedTextColor.GOLD))
            } else {
                lore.add(ComponentUtils.merge(
                    ComponentUtils.create("Current Bid: ", NamedTextColor.GRAY),
                    ComponentUtils.create(EconomyService.formatMoney(auction.currentBid), NamedTextColor.GOLD)
                ))
                if (auction.hasBids()) {
                    lore.add(ComponentUtils.merge(
                        ComponentUtils.create("Bids: ", NamedTextColor.GRAY),
                        ComponentUtils.create(auction.highestBidderName!!, NamedTextColor.WHITE)
                    ))
                } else {
                    lore.add(ComponentUtils.create("No bids yet", NamedTextColor.GRAY))
                }
            }

            lore.add(ComponentUtils.merge(
                ComponentUtils.create("Time Left: ", NamedTextColor.GRAY),
                ComponentUtils.create(auction.getFormattedTimeRemaining(), NamedTextColor.YELLOW)
            ))
            lore.add(ComponentUtils.EMPTY)
            lore.add(ComponentUtils.create("Click to manage!", NamedTextColor.YELLOW))

            meta.lore(ComponentUtils.cleanItalics(lore))
            displayItem.itemMeta = meta

            setButton(slot, displayItem) { _: InventoryClickEvent ->
                openSubMenu(MenuAuctionView(player, auction, this))
            }
        }

        setBackButton()
    }

    companion object {
        private const val ROWS = 6
    }
}
