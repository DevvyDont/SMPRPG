package xyz.devvydont.smprpg.gui.items

import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.GameMode
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.Recipe
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.gui.base.Pager
import xyz.devvydont.smprpg.gui.base.MenuButtonClickHandler
import xyz.devvydont.smprpg.gui.items.search.ItemBrowserCache
import xyz.devvydont.smprpg.gui.items.search.ItemSearchQuery
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.services.RecipeService.Companion.getRecipesFor
import xyz.devvydont.smprpg.services.RecipeService.Companion.getUsagesFor
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.formatting.Symbols

/*
 * Functions as a server side version of J/NEI. Players can view this interface to view custom items and their recipes.
 */
class MenuItemBrowser @JvmOverloads constructor(
    parent: MenuBase?,
    player: Player,
    /**
     * Retrieve the query that is currently being used for this display.
     * 
     * @return A string representing what the user input via command.
     */
    val query: String? = ""
) : MenuBase(player, ROWS) {
    private val queriedItems: MutableList<ItemStack> = ArrayList<ItemStack>()
    private val pager = Pager(contentSlots.size)

    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        super.handleInventoryOpened(event)
        this.queryItems()
        this.render()
        event.titleOverride(
            ComponentUtils.merge(
                ComponentUtils.create(Symbols.OFFSET_NEG_1 + Symbols.RECIPE_MENU, NamedTextColor.WHITE),  // Background
                ComponentUtils.create(
                    Symbols.OFFSET_NEG_128 + Symbols.OFFSET_NEG_32 + Symbols.OFFSET_NEG_2 + "Item Directory: " + (if (query!!.isEmpty()) "All Items" else query),
                    Symbols.INVENTORY_TITLE_COLOR
                )
            )
        )
    }

    /**
     * Use our currently defined query to return a fresh new list of items that we should render on the interface.
     * This only needs to be called when the query is either first set, or when we update the query.
     * After calling this method, the items can be viewed either via state or return value, as they will be the same list.
     * 
     * @return A list of item stacks representing items that we should render on the display.
     */
    private fun queryItems(): MutableList<ItemStack> {
        // First, we can throw out our old item query since we are overwriting it anyway.
        this.queriedItems.clear()

        // The cache already holds fully display-ready items with their searchable fields pre-indexed, so querying is
        // just running each item through the parsed query. We store references (not clones) since Bukkit copies items
        // on insert into the inventory, and the click handler clones before ever handing one to a player.
        val parsedQuery = ItemSearchQuery.parse(query ?: "")
        for (cached in ItemBrowserCache.items())
            if (parsedQuery.matches(cached))
                this.queriedItems.add(cached.displayItem)

        return queriedItems
    }

    /**
     * Determine what to do when a certain item stack is clicked. For example, if a craftable item was clicked, we
     * should display a sub menu containing the recipe of the item.
     * 
     * @param itemStack
     */
    private fun handleClick(event: InventoryClickEvent, itemStack: ItemStack) {
        this.sounds.playActionConfirm()

        // If the player is in creative mode and this is a shift click, give it to them.
        if (this.player.gameMode == GameMode.CREATIVE && event.isShiftClick) {
            this.playSound(Sound.ENTITY_ITEM_PICKUP, 1f, .5f)
            val item = itemStack.clone()
            SMPRPG.getService(ItemService::class.java).ensureItemStackUpdated(item)
            this.player.inventory.addItem(item)
            return
        }

        if (itemStack.type == Material.AIR) return
        // Get a clean version of the item w/o modified lore so that we can properly query recipes.
        val clean = ItemService.blueprint(itemStack).generate()

        // Right-click: show what this item is used in. Left-click: show how to make it.
        if (event.isRightClick) {
            val usages: MutableList<Recipe> = getUsagesFor(clean)
            if (usages.isEmpty()) return
            MenuUsageViewer(this.player, this, itemStack, usages).openMenu()
            return
        }

        val recipes: MutableList<Recipe> = getRecipesFor(clean)
        if (recipes.isEmpty()) return
        MenuRecipeViewer(this.player, this, recipes, itemStack).openMenu()
    }

    /**
     * Renders the inventory based on the state of this instance. Factors in current page and the current query
     * to decide what to display on the page.
     */
    fun render() {
        this.clear()
        this.setBorderEdge()

        // The items are already display-ready (lore and recipe tooltip were baked in when the cache was built), so showing
        // one is just a slot placement.
        showPage(pager, queriedItems, this::render) { slot, item ->
            setButton(slot, item) { event -> handleClick(event, item) }
        }

        // Close button
        this.setButton((ROWS - 1) * 9 + 4, BUTTON_EXIT, MenuButtonClickHandler { _: InventoryClickEvent ->
            this.closeMenu()
            this.sounds.playMenuClose()
        })
    }

    companion object {
        const val ROWS: Int = 6
    }
}
