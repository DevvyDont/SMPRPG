package xyz.devvydont.smprpg.gui.base

import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.CustomModelData
import io.papermc.paper.datacomponent.item.TooltipDisplay
import net.kyori.adventure.key.Key
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.event.inventory.ClickType
import org.bukkit.event.inventory.InventoryAction
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryCloseEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.util.animations.AnimationService
import xyz.devvydont.smprpg.util.animations.blockers.WaitFor
import xyz.devvydont.smprpg.util.animations.playback.AnimationHandle
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

/**
 * A menu that is displayed to a player. Clicks do nothing except on buttons. To let players put items in a menu, override
 * [itemSlots], and [canPlace] to limit what fits. Those items go back to the player when the menu closes, unless the menu
 * overrides [handleItemsOnClose].
 */
abstract class MenuBase @JvmOverloads constructor(// ---------
    //   State
    // ---------
    @JvmField protected val player: Player, rows: Int, parentMenu: MenuBase? = null
) : Listener {
    protected val parentMenu: MenuBase?
    @JvmField
    protected val inventory: Inventory
    @JvmField
    protected val sounds: MenuSoundManager

    private var shouldPlayOpeningSound = false
    protected var shouldPlayClosingSound = false
    private var activeAnimation: AnimationHandle? = null
    private val buttonSlots: MutableMap<Int, MenuButtonClickHandler> = HashMap()


    // ----------------
    //   Constructors
    // ----------------
    init {
        this.inventory = Bukkit.createInventory(player, 9 * rows)
        this.sounds = MenuSoundManager(player)
        this.parentMenu = parentMenu
    }

    // --------------
    //   Visibility
    // --------------
    /**
     * Opens/updates the inventory UI to this menu.
     */
    fun openMenu() {
        this.openMenu(true)
    }

    /**
     * Opens/updates the inventory UI to this menu.
     * Used internally to manage the sounds that are played.
     * 
     * @param playOpeningSound True if the opening sound should be played, otherwise false.
     */
    private fun openMenu(playOpeningSound: Boolean) {
        // The opening sound should only play if this is the initial menu.
        this.shouldPlayOpeningSound = playOpeningSound
        this.shouldPlayClosingSound = true

        // Open the UI
        Bukkit.getPluginManager().registerEvents(this, SMPRPG.plugin)
        this.player.openInventory(this.inventory)
    }

    /**
     * Updates the inventory UI to the specified sub menu, closing this menu.
     */
    protected fun openSubMenu(subMenu: MenuBase) {
        // Play the transition sound
        this.sounds.playMenuOpenSub()

        // Block our closing sound and the sub menus opening sound.
        this.shouldPlayClosingSound = false
        subMenu.openMenu(false)
    }

    /**
     * Updates the inventory UI to the parent menu, closing this menu.
     */
    protected fun openParentMenu() {
        // Report if there's no parent menu.
        checkNotNull(this.parentMenu) { "No parent menu provided" }

        // Play the transition sound
        this.sounds.playMenuOpenParent()

        // Block our closing sound and the sub menus opening sound.
        this.shouldPlayClosingSound = false
        this.parentMenu.openMenu(false)
    }

    /**
     * Closes the inventory UI completely.
     */
    fun closeMenu() {
        this.player.closeInventory()
    }


    // ----------
    //   Events
    // ----------
    @EventHandler
    fun onInventoryOpened(event: InventoryOpenEvent) {
        val eventForOtherInventory = event.inventory != this.inventory
        if (eventForOtherInventory) {
            return
        }

        openMenus.add(this)

        if (this.shouldPlayOpeningSound) {
            this.sounds.playMenuOpen()
        }

        this.handleInventoryOpened(event)
    }

    @EventHandler
    fun onInventoryClicked(event: InventoryClickEvent) {
        val eventForOtherInventory = event.inventory != this.inventory
        if (eventForOtherInventory) {
            return
        }

        // Explicitly disable number key modifications.
        if (event.click == ClickType.NUMBER_KEY) {
            event.isCancelled = true
            return
        }

        // Here we use the raw slot index instead of the slot index.
        // This is because buttons should only be inside the menu inventory.
        // The index returned by event.getSlot() is relative to the clicked inventory.
        // As the menu is slot index 0 to something, we can use the raw index and skip inventory checks.
        val clickHandler = this.buttonSlots.getOrDefault(event.rawSlot, null)
        if (clickHandler != null) {
            event.isCancelled = true
            clickHandler.handleClick(event)
            return
        }

        if (event.isCancelled)
            return

        // Collects matching items from every slot, previews included.
        if (event.click == ClickType.DOUBLE_CLICK) {
            event.isCancelled = true
            return
        }

        if (!this.isClickAllowed(event)) {
            event.isCancelled = true
            this.handleClickDenied()
            return
        }

        val isMovingIntoMenu = event.action == InventoryAction.MOVE_TO_OTHER_INVENTORY && event.clickedInventory != this.inventory
        if (isMovingIntoMenu) {
            event.isCancelled = true
            this.moveIntoMenu(event)
        }

        this.scheduleItemsChanged()
    }

    private fun isClickAllowed(event: InventoryClickEvent): Boolean {
        if (!this.allowsOwnInventory)
            return false

        return when (event.clickedInventory) {
            null -> event.action in CURSOR_DROPS
            this.inventory -> this.isMenuSlotClickAllowed(event)
            else -> this.isOwnSlotClickAllowed(event)
        }
    }

    /** Only actions listed here are allowed, so new ones that Minecraft adds stay blocked until someone checks them. */
    private fun isMenuSlotClickAllowed(event: InventoryClickEvent): Boolean {
        val slotIndex = event.slot
        if (slotIndex !in this.itemSlots)
            return false

        return when (event.action) {
            InventoryAction.NOTHING -> true
            in TAKES_FROM_SLOT -> this.canTake(slotIndex)
            in PLACES_CURSOR -> this.canPlace(slotIndex, event.cursor)
            else -> false
        }
    }

    private fun isOwnSlotClickAllowed(event: InventoryClickEvent): Boolean {
        if (event.action in UNSAFE_ACTIONS)
            return false

        val item = event.currentItem
        if (item == null || item.isEmpty)
            return true

        if (!this.canMoveOwnItem(item))
            return false

        return event.action != InventoryAction.MOVE_TO_OTHER_INVENTORY || this.canShiftClick(item)
    }

    /**
     * Moves a shift-clicked item into the slots that accept it. Vanilla would also add it to matching items in previews and
     * decorations, which are overwritten later.
     */
    private fun moveIntoMenu(event: InventoryClickEvent) {
        val item = event.currentItem ?: return
        val targets = this.itemSlots.filter { it !in this.buttonSlots && this.canPlace(it, item) }
        val (occupied, empty) = targets.partition { this.getItem(it)?.isEmpty == false }
        var remaining = item.amount
        for (slotIndex in occupied + empty)
            remaining -= this.insert(slotIndex, item, remaining)

        if (remaining == item.amount) {
            this.handleClickDenied()
            return
        }
        event.currentItem = if (remaining > 0) item.asQuantity(remaining) else null
    }

    /** Adds up to [amount] of an item to a slot, and returns how many fit. */
    private fun insert(slotIndex: Int, item: ItemStack, amount: Int): Int {
        val existing = this.getItem(slotIndex)?.takeUnless { it.isEmpty }
        if (existing != null && !existing.isSimilar(item))
            return 0

        val held = existing?.amount ?: 0
        val limit = this.inventory.maxStackSize.coerceAtMost(item.maxStackSize)
        val inserted = amount.coerceAtMost(limit - held)
        if (inserted <= 0)
            return 0

        this.inventory.setItem(slotIndex, item.asQuantity(held + inserted))
        return inserted
    }

    /** Waits for the server to finish the click first. If the menu closes before that, it has already handled its items. */
    private fun scheduleItemsChanged() {
        Bukkit.getScheduler().runTask(SMPRPG.plugin, Runnable {
            if (this in openMenus)
                this.handleItemsChanged()
        })
    }

    /** Blocks drags that touch any menu slot that doesn't accept the dragged item. */
    @EventHandler(ignoreCancelled = true)
    fun onInventoryDragged(event: InventoryDragEvent) {
        if (event.inventory != this.inventory)
            return

        val menuSlots = event.rawSlots.filter { it < this.inventory.size }
        val isAllowed = this.allowsOwnInventory && menuSlots.all { this.isItemSlotFor(it, event.oldCursor) }
        if (!isAllowed) {
            event.isCancelled = true
            return
        }

        this.scheduleItemsChanged()
    }

    private fun isItemSlotFor(slotIndex: Int, item: ItemStack): Boolean =
        slotIndex in this.itemSlots && slotIndex !in this.buttonSlots && this.canPlace(slotIndex, item)

    @EventHandler
    fun onInventoryClosed(event: InventoryCloseEvent) {
        val eventForOtherInventory = event.inventory != this.inventory
        if (eventForOtherInventory) {
            return
        }

        if (this.shouldPlayClosingSound) {
            this.sounds.playMenuClose()
        }

        openMenus.remove(this)
        try {
            this.stopAnimation()
            this.handleItemsOnClose()
            this.handleInventoryClosed(event)
        } finally {
            HandlerList.unregisterAll(this)
        }
    }


    // -------------
    //   Overrides
    // -------------
    /**
     * Called when the menu is displayed.
     */
    protected open fun handleInventoryOpened(event: InventoryOpenEvent) {
    }

    /**
     * The menu slots that players can put items in and take items from. Every other slot is locked. This is read on each
     * click, so it can depend on what the menu currently shows.
     */
    protected open val itemSlots: Iterable<Int> get() = emptyList()

    /** Whether the player can use their own inventory and cursor while this menu is open. */
    protected open val allowsOwnInventory: Boolean get() = this.itemSlots.any()

    /** Whether an item may go into one of the [itemSlots]. Applies to clicks, shift-clicks and drags. */
    protected open fun canPlace(slotIndex: Int, item: ItemStack): Boolean = true

    /** Whether one of the [itemSlots] may be emptied. Swapping its item for another one only needs [canPlace]. */
    protected open fun canTake(slotIndex: Int): Boolean = true

    /** Whether the player may move an item in their own inventory. Menus that edit an item must keep it in place. */
    protected open fun canMoveOwnItem(item: ItemStack): Boolean = true

    /** Whether shift-clicking an item may move it into the menu. Can warn the player if it returns false. */
    protected open fun canShiftClick(item: ItemStack): Boolean = true

    /** Called when a click on anything but a button was blocked. */
    protected open fun handleClickDenied() {
    }

    /** Called after clicks or drags may have changed the items in the menu, or the player's own. */
    protected open fun handleItemsChanged() {
    }

    /**
     * Decides what happens to the items in the [itemSlots] when the menu closes. They go back to the player unless a menu
     * stores or uses them, in which case it must not return them as well.
     */
    protected open fun handleItemsOnClose() {
        this.returnItems()
    }

    /**
     * Called when the menu is closed.
     */
    protected open fun handleInventoryClosed(event: InventoryCloseEvent) {
    } // ------------------------
    //   Inventory Operations
    // ------------------------


    /**
     * Gets the item stored in one of menu inventory slots.
     * 
     * @param slotIndex The index of the inventory slot.
     * @return The item stored in the inventory slot or null if the slot is empty.
     */
    protected fun getItem(slotIndex: Int): ItemStack? {
        if (slotIndex < 0 || slotIndex >= this.inventory.size) {
            return null
        }
        return this.inventory.getItem(slotIndex)
    }

    protected val items: Array<ItemStack?>
        /**
         * Gets all the items stored in the menus inventory.
         * 
         * @return An array containing all the item stacks stored in the menu.
         */
        get() = this.inventory.contents

    protected val inventorySize: Int
        /**
         * Returns the size of the underlying inventory.
         * 
         * @return The size of menu inventory.
         */
        get() = this.inventory.size

    /** Moves everything in the [itemSlots] to the player's inventory, and drops what doesn't fit. */
    protected fun returnItems() {
        for (slotIndex in this.itemSlots) {
            if (slotIndex in this.buttonSlots)
                continue
            val item = this.getItem(slotIndex)?.clone() ?: continue
            this.inventory.setItem(slotIndex, null)
            this.giveItemToPlayer(item)
        }
    }

    /** Removes [amount] items from a slot, clearing it if nothing remains. */
    protected fun consumeItem(slotIndex: Int, amount: Int) {
        val item = this.getItem(slotIndex) ?: return
        val remaining = item.amount - amount
        this.inventory.setItem(slotIndex, if (remaining > 0) item.asQuantity(remaining) else null)
    }

    /**
     * Sends a message to the player that is viewing this menu inventory.
     * 
     * @param component The component to send to the player's chat.
     */
    protected fun sendMessageToPlayer(component: Component) {
        this.player.sendMessage(component)
    }

    /**
     * Sets the maximum size a stack can be.
     * 
     * @param maxStackSize The maximum stack size.
     */
    protected fun setMaxStackSize(maxStackSize: Int) {
        this.inventory.maxStackSize = maxStackSize
    }

    /**
     * Sets one of the menu inventory slots to the specified item.
     * 
     * @param slotIndex The inventory slot to update.
     * @param material  The material to create an item stack out of.
     */
    protected fun setSlot(slotIndex: Int, material: Material) {
        this.setSlot(slotIndex, ItemStack(material))
    }

    /**
     * Sets one of the menu inventory slots to the specified item.
     * 
     * @param slotIndex The inventory slot to update.
     * @param itemStack The item to insert.
     */
    protected fun setSlot(slotIndex: Int, itemStack: ItemStack) {
        check(!slotIndexOutsideMenuBounds(slotIndex)) { "Provided slot index is outside the bounds of the menu inventory." }

        this.inventory.setItem(slotIndex, itemStack)
    }

    /**
     * Sets all the menu inventory slots to the specified item.
     * 
     * @param material The material to create an item stack out of.
     */
    protected fun setSlots(material: Material) {
        this.setSlots(ItemStack(material))
    }

    /**
     * Sets all the menu inventory slots to the specified item.
     * 
     * @param itemStack The item to insert.
     */
    protected fun setSlots(itemStack: ItemStack) {
        for (slotIndex in 0..<this.inventory.size) {
            this.setSlot(slotIndex, itemStack)
        }
    }

    /**
     * Converts one of the menu inventory slots to be a button.
     * 
     * @param slotIndex The inventory slot to convert.
     * @param itemStack The item to represent the button.
     * @param handler   The function to invoke when the button is pressed.
     */
    protected fun setButton(slotIndex: Int, itemStack: ItemStack, handler: MenuButtonClickHandler) {
        check(!slotIndexOutsideMenuBounds(slotIndex)) { "Provided slot index is outside the bounds of the menu inventory." }

        this.setSlot(slotIndex, itemStack)
        this.buttonSlots[slotIndex] = handler
    }

    /**
     * Replaces instances of an item in the menus inventory with another one.
     * 
     * @param oldItem The item to replace.
     * @param newItem The item to replace the old item with.
     */
    protected fun replaceSlots(oldItem: ItemStack, newItem: ItemStack) {
        for (slotIndex in 0..<this.inventory.size) {
            val shouldReplace = oldItem == this.getItem(slotIndex)
            if (shouldReplace) {
                this.setSlot(slotIndex, newItem)
            }
        }
    }

    /**
     * Removes all items from the menus inventory.
     */
    fun clear() {
        this.inventory.clear()
        this.buttonSlots.clear()
    }

    /**
     * Removes an item from the menus inventory.
     * 
     * @param slotIndex The index of the inventory slot to clear.
     */
    protected fun clearSlot(slotIndex: Int) {
        check(!slotIndexOutsideMenuBounds(slotIndex)) { "Provided slot index is outside the bounds of the menu inventory." }

        this.inventory.setItem(slotIndex, null)
        this.buttonSlots.remove(slotIndex)
    }


    // -----------
    //   Borders
    // -----------
    /**
     * Creates a border around the perimeter of the menus inventory.
     */
    fun setBorderEdge() {
        val canApplyBorder = this.inventory.size >= (3 * 9)
        require(canApplyBorder) { "Edge borders can only be applied to menus with 3 or more rows" }

        for (slotIndex in 0..<this.inventory.size) {
            val isTopSlot = slotIndex <= 8
            val isBottomSlot = this.inventory.size - slotIndex <= 9
            val isSideSlot = slotIndex % 9 == 0 || slotIndex % 9 == 8
            if (isTopSlot || isBottomSlot || isSideSlot) {
                this.setSlot(slotIndex, BORDER_NORMAL)
            }
        }
    }

    // -----------
    //   Borders
    // -----------
    /**
     * Creates a border around the perimeter of the menus inventory.
     * Forces the glass panes to render without resource pack overrides.
     * If you want resource pack overrides, use setBorderEdge()
     */
    fun setBorderEdgeForced() {
        val canApplyBorder = this.inventory.size >= (3 * 9)
        require(canApplyBorder) { "Edge borders can only be applied to menus with 3 or more rows" }

        for (slotIndex in 0..<this.inventory.size) {
            val isTopSlot = slotIndex <= 8
            val isBottomSlot = this.inventory.size - slotIndex <= 9
            val isSideSlot = slotIndex % 9 == 0 || slotIndex % 9 == 8
            if (isTopSlot || isBottomSlot || isSideSlot) {
                this.setSlot(slotIndex, BORDER_FORCED)
            }
        }
    }

    fun setBorderBottom() {
        // Make all the slots in the bottom row a border.

        for (slotIndex in this.inventory.size - 9..<this.inventory.size) this.setSlot(
            slotIndex,
            BORDER_NORMAL
        )
    }

    /**
     * Creates a border which covers every slot in the menus inventory.
     */
    protected fun setBorderFull() {
        this.setSlots(BORDER_NORMAL)
    }

    /**
     * Creates a border which covers every slot in the menus inventory, forcing the menu
     * to use black stained glass panes that don't respect the resource pack's override.
     * This can be swapped out for setBorderFull() when a UI is made in the resource pack.
     */
    protected fun setBorderFullForced() {
        this.setSlots(BORDER_FORCED)
    }


    /**
     * Plays an animation which signifies the user performed a valid operation.
     * 
     * @param playSound True if the success sound should be played, otherwise false.
     */
    // --------------
    //   Animations
    // --------------
    /**
     * Plays an animation which signifies the user performed a valid operation.
     */
    protected fun playSuccessAnimation(playSound: Boolean = true) {
        stopAnimation()
        val successBorder: ItemStack = createNamedItem(Material.LIME_STAINED_GLASS_PANE, Component.text(""))
        this.activeAnimation = SMPRPG.getService(AnimationService::class.java).playOnce(
            {
                if (playSound) this.sounds.playActionConfirm()
                this.replaceSlots(BORDER_NORMAL, successBorder)
                WaitFor.milliseconds(200)
            },
            {
                this.replaceSlots(successBorder, BORDER_NORMAL)
                WaitFor.nothing()
            }
        )
    }

    /**
     * Plays an animation which signifies the user performed an invalid operation.
     * 
     * @param playSound True if the error sound should be played, otherwise false.
     */
    /**
     * Plays an animation which signifies the user performed an invalid operation.
     */
    protected fun playInvalidAnimation(playSound: Boolean = true) {
        stopAnimation()
        val errorBorder: ItemStack = createNamedItem(Material.RED_STAINED_GLASS_PANE, Component.text(""))
        this.activeAnimation = SMPRPG.getService(AnimationService::class.java).playOnce(
            {
                if (playSound) this.sounds.playActionError()
                this.replaceSlots(BORDER_NORMAL, errorBorder)
                WaitFor.milliseconds(200)
            },
            {
                this.replaceSlots(errorBorder, BORDER_NORMAL)
                WaitFor.nothing()
            }
        )
    }

    /**
     * Stops and cleans up any animation that is currently active.
     */
    protected fun stopAnimation() {
        if (this.activeAnimation != null) {
            this.activeAnimation!!.stop()
            this.activeAnimation = null
        }
    }


    // -----------
    //   Presets
    // -----------
    /** The slots inside an edge border, where menus show their lists. */
    protected val contentSlots: List<Int>
        get() {
            val lastRow = this.inventory.size / ROW_LENGTH - 1
            return (0..<this.inventory.size).filter { it / ROW_LENGTH in 1..<lastRow && it % ROW_LENGTH in 1..<ROW_LENGTH - 1 }
        }

    /**
     * Shows one page of a list in the [contentSlots], with buttons to turn the page.
     *
     * @param render Redraws the whole menu, which must clear it first.
     * @param place  Shows one item in a slot.
     */
    protected fun <T> showPage(pager: Pager, items: List<T>, render: Runnable, place: (Int, T) -> Unit) {
        for ((slotIndex, item) in this.contentSlots.zip(pager.pageOf(items)))
            place(slotIndex, item)
        this.setPageButtons(pager, render)
    }

    /**
     * Adds buttons to turn the page, in the bottom corners by default. There are none if everything fits on one page.
     *
     * @param render     Redraws the menu for the new page.
     * @param beforeTurn Runs while the old page is still showing, so that menus which hold items can save it.
     */
    protected fun setPageButtons(
        pager: Pager,
        render: Runnable,
        previousSlot: Int = this.inventory.size - ROW_LENGTH,
        nextSlot: Int = this.inventory.size - 1,
        beforeTurn: Runnable = Runnable { }
    ) {
        if (pager.count == 1)
            return

        val position = ComponentUtils.create(" (${pager.index + 1}/${pager.count})", NamedTextColor.GRAY)
        fun setPageButton(slotIndex: Int, button: ItemStack, pages: Int, playSound: () -> Unit) {
            val numbered = button.clone()
            numbered.editMeta { it.displayName(it.displayName()?.append(position)) }
            this.setButton(slotIndex, numbered) { _ ->
                beforeTurn.run()
                pager.turn(pages)
                render.run()
                playSound()
            }
        }
        setPageButton(previousSlot, BUTTON_PAGE_PREVIOUS, -1, this.sounds::playPagePrevious)
        setPageButton(nextSlot, BUTTON_PAGE_NEXT, 1, this.sounds::playPageNext)
    }

    /**
     * Creates a context aware back/close button.
     * 
     * @param slotIndex The slot to place the button in.
     */
    protected fun setBackButton(slotIndex: Int) {
        if (this.parentMenu == null) {
            this.setButton(
                slotIndex,
                BUTTON_EXIT
            ) { e: InventoryClickEvent -> this.closeMenu() }
        } else {
            this.setButton(
                slotIndex,
                BUTTON_BACK
            ) { e: InventoryClickEvent -> this.openParentMenu() }
        }
    }

    /**
     * Creates a context aware back/close button by automatically assuming the caller wants to place it at the bottom
     * of the menu, in the center.
     */
    protected fun setBackButton() {
        this.setBackButton(this.inventorySize - 5) // Shift 5 slots from the end.
    }

    /**
     * Plays a one-shot sound on the player's client.
     * 
     * @param sound  The sound effect to play.
     * @param volume How loud the sound should be.
     * @param pitch  The pitch of the sound effect.
     */
    // -----------
    //   Helpers
    // -----------
    /**
     * Plays a one-shot sound on the player's client.
     * 
     * @param sound The sound effect to play.
     */
    protected fun playSound(sound: Sound, volume: Float = 1.0f, pitch: Float = 1.0f) {
        this.player.playSound(this.player.location, sound, volume, pitch)
    }

    /**
     * Attempts to add the specified item to the players inventory. Dead players get it dropped where they died, because
     * their drops are already decided and their inventory is about to be deleted.
     * 
     * @param item The item to give to the player.
     */
    protected fun giveItemToPlayer(item: ItemStack) {
        if (this.player.isDead) {
            this.player.world.dropItemNaturally(this.player.location, item)
            return
        }

        val overflow = this.player.inventory.addItem(item)
        for (overflowItem in overflow.entries) {
            this.player.world.dropItemNaturally(this.player.eyeLocation, overflowItem.value)
        }
    }

    /**
     * Returns if the provided slot index is outside the bounds of the menu inventory.
     * 
     * @param slotIndex The relative or raw slot index to check.
     * @return True if it's outside the bounds, otherwise false.
     */
    protected fun slotIndexOutsideMenuBounds(slotIndex: Int): Boolean {
        return slotIndex < 0 || this.inventory.size <= slotIndex
    }

    companion object {

        private const val ROW_LENGTH = 9

        private val TAKES_FROM_SLOT = setOf(
            InventoryAction.PICKUP_ALL, InventoryAction.PICKUP_SOME, InventoryAction.PICKUP_HALF, InventoryAction.PICKUP_ONE,
            InventoryAction.DROP_ALL_SLOT, InventoryAction.DROP_ONE_SLOT, InventoryAction.MOVE_TO_OTHER_INVENTORY,
        )
        private val PLACES_CURSOR = setOf(
            InventoryAction.PLACE_ALL, InventoryAction.PLACE_SOME, InventoryAction.PLACE_ONE, InventoryAction.SWAP_WITH_CURSOR,
        )
        private val CURSOR_DROPS = setOf(InventoryAction.DROP_ALL_CURSOR, InventoryAction.DROP_ONE_CURSOR, InventoryAction.NOTHING)

        /** These can move items in slots other than the clicked one, such as previews or the item that the menu edits. */
        private val UNSAFE_ACTIONS = setOf(
            InventoryAction.COLLECT_TO_CURSOR, InventoryAction.HOTBAR_SWAP, InventoryAction.HOTBAR_MOVE_AND_READD,
            InventoryAction.UNKNOWN,
        )

        /**
         * Every menu currently open on the server. Maintained on open/close (all on the main thread, so a plain
         * set is safe). Lets systems like the recipe reload find and close menus by kind via [closeMatching].
         */
        private val openMenus: MutableSet<MenuBase> = HashSet()

        /**
         * Force-close every open menu matching [predicate] (e.g. all [IRecipeDependentMenu]s before a recipe
         * reload). Iterates a snapshot, since each close removes the menu from [openMenus].
         *
         * @return the number of menus closed.
         */
        @JvmStatic
        fun closeMatching(predicate: (MenuBase) -> Boolean): Int {
            val targets = openMenus.filter(predicate)
            for (menu in targets)
                menu.closeMenu()
            return targets.size
        }

        // -----------
        //   Presets
        // -----------

        /**
         * A border that doesn't use the resource pack's invisible texture override to make the slot appear empty.
         * This is used for slots that are intentionally left empty, but should not be interacted with.
         * We can use this variant of the border if a UI isn't made yet so we need the legacy black glass to fill the void.
         */
        @JvmField
        protected val BORDER_FORCED: ItemStack = createNamedItem(Material.BLACK_STAINED_GLASS_PANE, Component.text(""))

        /**
         * The default border for filler/non-interactive slots.
         *
         * Backed by black stained glass, but the resource pack overrides its item model with `smprpg:empty`
         * (which resolves to `minecraft:empty`), so the client renders nothing at all. The slot therefore looks
         * completely empty while still occupying the slot to block interaction. Its tooltip is also hidden.
         *
         * Use this for the "blank space" around a menu's content. Visually it differs from [BORDER_VOID] only in
         * that this one is invisible, whereas [BORDER_VOID] shows a styled void-slot texture.
         */
        @JvmField
        protected val BORDER_NORMAL: ItemStack = createNamedItem(Material.BLACK_STAINED_GLASS_PANE, Component.text(""))

        /**
         * A decorative, intentionally-visible filler for "void" slots.
         *
         * Backed by black stained glass, but the resource pack overrides its item model with `smprpg:ui/void_slot`,
         * so the client renders a custom void-slot texture instead of nothing. Its tooltip is also hidden.
         *
         * Use this when an empty slot should be clearly shown as a deliberate void (e.g. an inactive/locked region)
         * rather than blending in. The only difference from [BORDER_NORMAL] is the rendered appearance: this one
         * draws a void-slot graphic, while [BORDER_NORMAL] draws nothing.
         */
        @JvmField
        protected val BORDER_VOID: ItemStack = createNamedItem(Material.BLACK_STAINED_GLASS_PANE, Component.text(""))
        private val BUTTON_PAGE_NEXT: ItemStack =
            createNamedItem(Material.ARROW, Component.text("Next Page ->", NamedTextColor.BLUE))
        private val BUTTON_PAGE_PREVIOUS: ItemStack =
            createNamedItem(Material.ARROW, Component.text("<- Previous Page", NamedTextColor.BLUE))
        @JvmField
        protected val BUTTON_BACK: ItemStack =
            createNamedItem(Material.ARROW, Component.text("Back", NamedTextColor.BLUE))
        @JvmField
        protected val BUTTON_EXIT: ItemStack =
            createNamedItem(Material.BARRIER, Component.text("Exit", NamedTextColor.RED))

        init {
            BORDER_FORCED.setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().hideTooltip(true))
            BORDER_NORMAL.setData(DataComponentTypes.ITEM_MODEL, Key.key("smprpg:empty"))
            BORDER_NORMAL.setData(DataComponentTypes.TOOLTIP_DISPLAY,
                TooltipDisplay.tooltipDisplay().hideTooltip(true).build());
            BORDER_VOID.setData(DataComponentTypes.ITEM_MODEL, Key.key("smprpg:ui/void_slot"))
            BORDER_VOID.setData(DataComponentTypes.TOOLTIP_DISPLAY,
                TooltipDisplay.tooltipDisplay().hideTooltip(true).build());
            BUTTON_PAGE_NEXT.setData(DataComponentTypes.ITEM_MODEL, Key.key("smprpg:ui/right_arrow"))
            BUTTON_PAGE_PREVIOUS.setData(DataComponentTypes.ITEM_MODEL, Key.key("smprpg:ui/left_arrow"))
            BUTTON_BACK.setData(DataComponentTypes.ITEM_MODEL, Key.key("smprpg:ui/left_arrow"))
            BUTTON_EXIT.setData(DataComponentTypes.ITEM_MODEL, Key.key("smprpg:ui/close"))
        }

        /**
         * Creates an item stack with a custom name.
         * 
         * @param material The type of the item to create an item stack of.
         * @param name     The name to apply to the item stack.
         * @return The named item stack.
         */
        @JvmStatic
        protected fun createNamedItem(material: Material, name: String?): ItemStack {
            val item = ItemStack(material)
            val meta = item.itemMeta
            meta.displayName(ComponentUtils.create(name, NamedTextColor.WHITE).decoration(TextDecoration.ITALIC, false))
            item.setItemMeta(meta)
            return item
        }

        /**
         * Creates an item stack with a custom name.
         * 
         * @param material The type of the item to create an item stack of.
         * @param name     The name to apply to the item stack.
         * @return The named item stack.
         */
        @JvmStatic
        protected fun createNamedItem(material: Material, name: Component): ItemStack {
            val item = ItemStack(material)
            val meta = item.itemMeta
            meta.displayName(name.decoration(TextDecoration.ITALIC, false))
            item.setItemMeta(meta)
            return item
        }

        /**
         * Renames an item stack with a custom name.
         *
         * @param material The type of the item to create an item stack of.
         * @param name     The name to apply to the item stack.
         * @return The named item stack.
         */
        @JvmStatic
        protected fun renameItem(item: ItemStack, name: Component): ItemStack {
            val meta = item.itemMeta
            meta.displayName(name.decoration(TextDecoration.ITALIC, false))
            item.setItemMeta(meta)
            return item
        }

        @JvmStatic
        protected fun markItemNoRender(item: ItemStack) {
            item.setData<CustomModelData?>(
                DataComponentTypes.CUSTOM_MODEL_DATA, CustomModelData.customModelData()
                    .addString("smprpg:no_render")
                    .build()
            )
        }
    }
}
