package xyz.devvydont.smprpg.market.gui.bazaar

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.gui.base.Pager
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.market.MarketService
import xyz.devvydont.smprpg.market.bazaar.BazaarDemandDisplay
import xyz.devvydont.smprpg.market.bazaar.BazaarItem
import xyz.devvydont.smprpg.market.bazaar.BazaarPricingEngine
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

/**
 * Paginated list of items within a bazaar category.
 */
class MenuBazaarCategory(
    player: Player,
    private val displayTitle: String,
    private val itemProvider: () -> List<BazaarItem>,
    parentMenu: MenuBase? = null
) : MenuBase(player, ROWS, parentMenu) {

    private val pager = Pager(contentSlots.size)
    private var bazaarItems: List<BazaarItem> = emptyList()

    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        event.titleOverride(Component.text(displayTitle))
        refreshItems()
        render()
    }

    private fun refreshItems() {
        bazaarItems = itemProvider()
    }

    private fun render() {
        clear()
        setBorderEdge()

        val bazaarManager = SMPRPG.getService(MarketService::class.java).bazaarManager

        showPage(pager, bazaarItems, this::render) { slot, bazaarItem ->
            val buyPrice = BazaarPricingEngine.calculateBuyPrice(bazaarItem)
            val sellPrice = BazaarPricingEngine.calculateSellPrice(bazaarItem)

            val itemType = CustomItemType.entries.find { it.getKey() == bazaarItem.key }
            val compressionFlow = bazaarManager.findCompressionFlow(bazaarItem.key)

            val loreLines = mutableListOf(
                ComponentUtils.merge(
                    ComponentUtils.create("Buy Price: ", NamedTextColor.GRAY),
                    ComponentUtils.create(EconomyService.formatMoney(buyPrice), NamedTextColor.GOLD)
                ),
                ComponentUtils.merge(
                    ComponentUtils.create("Sell Price: ", NamedTextColor.GRAY),
                    ComponentUtils.create(EconomyService.formatMoney(sellPrice), NamedTextColor.GOLD)
                ),
                ComponentUtils.EMPTY,
            )
            loreLines.addAll(BazaarDemandDisplay.buildDemandLore(player, bazaarItem))
            loreLines.add(ComponentUtils.EMPTY)

            if (compressionFlow != null) {
                loreLines.add(ComponentUtils.create("Click to view tiers!", NamedTextColor.YELLOW))
            } else {
                loreLines.add(ComponentUtils.create("Click to buy/sell!", NamedTextColor.YELLOW))
            }

            val item = createBazaarDisplayItem(itemType, bazaarItem.displayName, loreLines, bazaarKey = bazaarItem.key)

            setButton(slot, item) { _: InventoryClickEvent ->
                if (compressionFlow != null) {
                    openSubMenu(MenuBazaarCompressionView(player, bazaarItem, compressionFlow, this))
                } else {
                    openSubMenu(MenuBazaarItemView(player, bazaarItem, this))
                }
            }
        }

        setBackButton()
    }

    companion object {
        private const val ROWS = 6

        /**
         * Creates an ItemStack for display in bazaar menus, preserving custom model data
         * so resource pack overrides render correctly. Falls back to Material lookup by
         * bazaar key, or PAPER if neither resolves.
         */
        fun createBazaarDisplayItem(
            itemType: CustomItemType?,
            displayName: String,
            lore: List<Component>,
            bazaarKey: String? = null
        ): ItemStack {
            val item = if (itemType != null) {
                SMPRPG.getService(ItemService::class.java).getCustomItem(itemType)
            } else {
                val material = bazaarKey?.let {
                    try { Material.valueOf(it.uppercase()) } catch (_: IllegalArgumentException) { null }
                }
                ItemStack(material ?: Material.PAPER)
            }
            val meta = item.itemMeta
            meta.displayName(ComponentUtils.create(displayName, NamedTextColor.AQUA).decoration(TextDecoration.ITALIC, false))
            meta.lore(ComponentUtils.cleanItalics(lore))
            item.itemMeta = meta
            return item
        }
    }
}
