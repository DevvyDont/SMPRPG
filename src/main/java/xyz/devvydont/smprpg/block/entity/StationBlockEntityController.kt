package xyz.devvydont.smprpg.block.entity

import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.CustomModelData
import io.papermc.paper.datacomponent.item.TooltipDisplay
import net.kyori.adventure.key.Key
import net.momirealms.craftengine.bukkit.item.BukkitItemManager
import net.momirealms.craftengine.bukkit.util.ItemStackUtils
import net.momirealms.craftengine.bukkit.world.WorldlyContainerHolder
import net.momirealms.craftengine.core.block.ImmutableBlockState
import net.momirealms.craftengine.core.block.entity.BlockEntity
import net.momirealms.craftengine.core.block.entity.BlockEntityController
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker
import net.momirealms.craftengine.core.plugin.config.Config
import net.momirealms.craftengine.core.util.VersionHelper
import net.momirealms.craftengine.core.world.CEWorld
import net.momirealms.craftengine.core.world.Vec3d
import net.momirealms.craftengine.core.world.WorldPosition
import net.momirealms.craftengine.libraries.nbt.CompoundTag
import org.bukkit.GameEvent
import org.bukkit.GameMode
import org.bukkit.Location
import org.bukkit.Material
import org.bukkit.World
import org.bukkit.craftbukkit.inventory.CraftInventory
import org.bukkit.entity.HumanEntity
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryDragEvent
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.gui.base.ItemSlotClicks
import xyz.devvydont.smprpg.recipe.core.CustomRecipe
import xyz.devvydont.smprpg.recipe.core.RecipeRegistry
import xyz.devvydont.smprpg.services.RecipeService

/**
 * A block that turns ingredients into something over time, with one menu that everyone who opens it shares.
 *
 * It keeps, saves and drops the items, limits what players and hoppers can move, and tracks the progress. Stations decide
 * which recipe their ingredients make, whether they are able to work, and what a finished recipe uses up. They tick on the
 * main thread, and receive clicks from [xyz.devvydont.smprpg.listeners.block.StationListener].
 *
 * @param dataKey Where the station is saved inside its chunk.
 */
@Suppress("UnstableApiUsage")
abstract class StationBlockEntityController<R : CustomRecipe>(
    blockEntity: BlockEntity,
    private val dataKey: String,
    private val layout: StationLayout,
) : BlockEntityController(blockEntity) {

    /** A recipe that the current items can make, and whose result fits in the output. */
    private inner class Match(val recipe: R, val product: ItemStack)

    /** CraftEngine closes the menu of players who walk too far away from this position. */
    private val holder = WorldlyContainerHolder({ }, { center() })
    val container = StationContainer(this, layout, holder)
    val inventory: Inventory = CraftInventory(container)

    private val clicks = ItemSlotClicks(inventory, { layout.itemSlots }, ::canPlace, shiftClickSlots = ::shiftClickSlots)
    private val shownIcons = HashMap<Int, CustomModelData>()

    private var match: Match? = null
    private var matchedRegistry: RecipeRegistry? = null
    private var haveItemsChanged = true

    /** What [progress] counts towards. Kept while the station can't work, so that it resumes where it stopped. */
    private var recipe: R? = null
    private var progress = 0

    protected val world: World get() = blockEntity.world.world.platformWorld() as World

    init {
        holder.setInventory(inventory)
        val decoration = createDecoration(EMPTY_MODEL)
        for (slot in 0 until layout.size) {
            if (slot !in layout.itemSlots)
                container.setSilently(slot, decoration)
        }
    }

    /** The recipe that the current ingredients make. Only called after items or recipes have changed. */
    protected abstract fun findRecipe(registry: RecipeRegistry): R?

    protected abstract fun timeOf(recipe: R): Int

    /** Whether an item belongs in the extra slot of the layout. */
    protected abstract fun isExtraItem(item: ItemStack): Boolean

    /** How many ticks of progress to make right now, or 0 if the station can't work. */
    protected abstract fun work(): Int

    /** How much progress is lost for every tick that the station can't work. */
    protected abstract val decay: Int

    /** Takes what the recipe uses up, after its result was added to the output. */
    protected abstract fun consumeIngredients(recipe: R)

    /** Runs every tick before the station works, for effects and anything that passes with time. */
    protected abstract fun onTick()

    /** What the indicator should look like right now. */
    protected abstract fun indicator(): CustomModelData

    protected open fun onRecipeFinished(recipe: R) {}
    open fun onOpened(player: Player) {}
    protected open fun saveExtraData(data: CompoundTag) {}
    protected open fun loadExtraData(data: CompoundTag) {}

    // ------------
    //   Progress
    // ------------

    override fun <C : BlockEntityController?> createBlockEntityTicker(level: CEWorld, state: ImmutableBlockState): BlockEntityTicker<C> =
        createTickerHelper<C, StationBlockEntityController<*>>(BlockEntityTicker { _, _, _, station -> station.tick() })

    private fun tick() {
        onTick()
        val match = currentMatch()
        val work = if (match == null) 0 else work()
        if (match == null || work == 0)
            progress = (progress - decay).coerceAtLeast(0)
        else
            advance(match, work)
        drawIcons()
    }

    private fun advance(match: Match, work: Int) {
        if (match.recipe != recipe) {
            recipe = match.recipe
            progress = 0
        }
        progress += work
        if (progress <= timeOf(match.recipe))
            return

        progress = 0
        val output = inventory.getItem(layout.outputSlot)
        inventory.setItem(layout.outputSlot, match.product.asQuantity((output?.amount ?: 0) + match.product.amount))
        consumeIngredients(match.recipe)
        onRecipeFinished(match.recipe)
    }

    /** Creating the result is too slow for every tick, so this only looks again once something changed. */
    private fun currentMatch(): Match? {
        val registry = SMPRPG.getService(RecipeService::class.java).getRegistry()
        if (haveItemsChanged || registry !== matchedRegistry) {
            haveItemsChanged = false
            matchedRegistry = registry
            match = findMatch(registry)
        }
        return match
    }

    private fun findMatch(registry: RecipeRegistry): Match? {
        val recipe = findRecipe(registry) ?: return null
        val product = recipe.outputs.first().generate() ?: return null
        val output = inventory.getItem(layout.outputSlot)
        val hasRoom = output == null || (output.isSimilar(product) && output.amount + product.amount <= output.maxStackSize)
        return if (hasRoom) Match(recipe, product) else null
    }

    /** Removes some of the item in a slot. */
    protected fun consume(slot: Int, amount: Int) {
        val item = inventory.getItem(slot) ?: return
        inventory.setItem(slot, if (item.amount > amount) item.asQuantity(item.amount - amount) else null)
    }

    // ---------
    //   Items
    // ---------

    fun canPlace(slot: Int, item: ItemStack): Boolean = when (slot) {
        layout.extraSlot -> isExtraItem(item)
        else -> slot in layout.ingredientSlots
    }

    private fun shiftClickSlots(item: ItemStack): List<Int> =
        if (isExtraItem(item)) listOf(layout.extraSlot) else layout.ingredientSlots

    fun handleClick(event: InventoryClickEvent) {
        if (pickUpOutput(event) || !clicks.handle(event))
            event.isCancelled = true
    }

    fun handleDrag(event: InventoryDragEvent) {
        if (!clicks.allows(event))
            event.isCancelled = true
    }

    /** Adds the output to the same item on the cursor, like the result slot of a furnace. */
    private fun pickUpOutput(event: InventoryClickEvent): Boolean {
        val isOutput = event.clickedInventory == inventory && event.slot == layout.outputSlot
        if (!isOutput || event.isShiftClick || !(event.isLeftClick || event.isRightClick))
            return false

        val output = inventory.getItem(layout.outputSlot) ?: return false
        val cursor = event.cursor
        if (!cursor.isSimilar(output))
            return false

        val moved = output.amount.coerceAtMost(cursor.maxStackSize - cursor.amount)
        consume(layout.outputSlot, moved)
        event.whoClicked.setItemOnCursor(cursor.asQuantity(cursor.amount + moved))
        return true
    }

    fun onItemsChanged() {
        haveItemsChanged = true
        markChanged()
    }

    /** CraftEngine only writes chunks that it knows have changed, and it can't see changes to the items or the fuel. */
    protected fun markChanged() {
        blockEntity.world.blockEntityChanged(blockEntity.pos)
    }

    override fun onRemove() {
        inventory.close()
        val position = Vec3d.atCenterOf(blockEntity.pos)
        for (slot in layout.itemSlots) {
            val item = inventory.getItem(slot) ?: continue
            blockEntity.world.world.dropItemNaturally(position, BukkitItemManager.instance().wrap(item))
            container.setSilently(slot, null)
        }
    }

    override fun onUnload() {
        inventory.close()
    }

    // -----------
    //   Viewers
    // -----------

    /** Sculk sensors notice when the first player opens a station and when the last one closes it. */
    fun announce(event: GameEvent, player: HumanEntity) {
        val isUnnoticed = player.gameMode == GameMode.SPECTATOR
                || inventory.viewers.any { it != player && it.gameMode != GameMode.SPECTATOR }
        if (!isUnnoticed)
            world.sendGameEvent(player, event, center().let { org.bukkit.util.Vector(it.x(), it.y(), it.z()) })
    }

    private fun drawIcons() {
        val recipe = this.recipe
        val ratio = if (recipe == null) 0f else progress / timeOf(recipe).coerceAtLeast(1).toFloat()
        drawIcon(layout.indicatorSlot, layout.indicatorModel, indicator())
        drawIcon(layout.arrowSlot, layout.arrowModel, CustomModelData.customModelData().addFloat(ratio).build())
    }

    private fun drawIcon(slot: Int, model: String, data: CustomModelData) {
        if (shownIcons.put(slot, data) == data)
            return

        val icon = createDecoration(model)
        icon.setData(DataComponentTypes.CUSTOM_MODEL_DATA, data)
        container.setSilently(slot, icon)
    }

    // ----------
    //   Saving
    // ----------

    override fun saveCustomData(tag: CompoundTag) {
        val items = Array(layout.size) { slot -> if (slot in layout.itemSlots) inventory.getItem(slot) else null }
        val data = CompoundTag()
        data.putInt(VERSION_KEY, VersionHelper.WORLD_VERSION)
        data.put(ITEMS_KEY, ItemStackUtils.saveBukkitItemsAsListTag(items))
        saveExtraData(data)
        tag.put(dataKey, data)
    }

    override fun loadCustomData(tag: CompoundTag) {
        val data = tag.getCompound(dataKey) ?: return
        val version = data.getInt(VERSION_KEY, Config.itemDataFixerUpperFallbackVersion())
        data.getList(ITEMS_KEY)?.let { saved ->
            val items = ItemStackUtils.parseBukkitItems(saved, layout.size, version)
            for (slot in layout.itemSlots)
                container.setSilently(slot, items[slot])
        }
        loadExtraData(data)
    }

    // ------------
    //   Location
    // ------------

    private fun center(): WorldPosition = blockEntity.pos.let {
        WorldPosition(blockEntity.world.world, it.x + HALF_BLOCK, it.y + HALF_BLOCK, it.z + HALF_BLOCK)
    }

    /** The middle of the block, at some height above its bottom. */
    protected fun locationAt(height: Double): Location = blockEntity.pos.let {
        Location(world, it.x + HALF_BLOCK, it.y + height, it.z + HALF_BLOCK)
    }

    companion object {
        private const val VERSION_KEY = "data_version"
        private const val ITEMS_KEY = "items"
        private const val EMPTY_MODEL = "empty"
        private const val HALF_BLOCK = 0.5

        /** The station that an inventory belongs to, if any. */
        fun of(inventory: Inventory): StationBlockEntityController<*>? =
            ((inventory as? CraftInventory)?.inventory as? StationContainer)?.station

        private fun createDecoration(model: String): ItemStack = ItemStack.of(Material.BLACK_STAINED_GLASS_PANE).apply {
            setData(DataComponentTypes.ITEM_MODEL, Key.key("smprpg", model))
            setData(DataComponentTypes.TOOLTIP_DISPLAY, TooltipDisplay.tooltipDisplay().hideTooltip(true).build())
        }
    }
}
