package xyz.devvydont.smprpg.block.entity

import io.papermc.paper.datacomponent.item.CustomModelData
import net.momirealms.craftengine.core.block.entity.BlockEntity
import net.momirealms.craftengine.libraries.nbt.CompoundTag
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.inventory.ItemStack
import org.bukkit.persistence.PersistentDataType
import xyz.devvydont.smprpg.recipe.core.FreezerRecipe
import xyz.devvydont.smprpg.recipe.core.RecipeRegistry
import xyz.devvydont.smprpg.recipe.core.RecipeStationType
import xyz.devvydont.smprpg.services.ItemService

/** Turns one ingredient into another for as long as it has fuel. */
@Suppress("UnstableApiUsage")
class FreezerBlockEntityController(blockEntity: BlockEntity) :
    StationBlockEntityController<FreezerRecipe>(blockEntity, "smprpg:freezer", LAYOUT) {

    private var fuelTime = 0    // How many ticks are left of fuel
    private var fuelSupply = 0  // How many ticks the most recent fuel lasts for

    override val decay = 1

    override fun findRecipe(registry: RecipeRegistry): FreezerRecipe? {
        val ingredient = inventory.getItem(INGREDIENT_SLOT) ?: return null
        return registry.byStation(RecipeStationType.FREEZER)
            .filterIsInstance<FreezerRecipe>()
            .firstOrNull { it.input.matchesType(ingredient) }
    }

    override fun timeOf(recipe: FreezerRecipe) = recipe.time

    override fun isExtraItem(item: ItemStack) = fuelIn(item) > 0

    override fun work(): Int {
        if (fuelTime == 0)
            burnFuel()
        return if (fuelTime > 0) 1 else 0
    }

    private fun burnFuel() {
        val fuel = inventory.getItem(FUEL_SLOT) ?: return
        fuelSupply = fuelIn(fuel)
        fuelTime = fuelSupply
        if (fuelTime > 0)
            consume(FUEL_SLOT, 1)
    }

    override fun consumeIngredients(recipe: FreezerRecipe) = consume(INGREDIENT_SLOT, 1)

    override fun onTick() {
        if (fuelTime == 0)
            return

        fuelTime--
        world.spawnParticle(Particle.SNOWFLAKE, locationAt(1.0), 3, 0.15, 0.0, 0.15, 0.01)
        if (fuelTime % SOUND_INTERVAL == 0) {
            world.playSound(locationAt(0.0), Sound.ENTITY_BREEZE_IDLE_GROUND, 0.5f, 0.5f)
            markChanged()
        }
    }

    override fun indicator(): CustomModelData {
        val ratio = if (fuelSupply == 0) 0f else fuelTime / fuelSupply.toFloat()
        return CustomModelData.customModelData().addFloat(ratio).build()
    }

    override fun saveExtraData(data: CompoundTag) {
        data.putInt(FUEL_TIME_KEY, fuelTime)
        data.putInt(FUEL_SUPPLY_KEY, fuelSupply)
    }

    override fun loadExtraData(data: CompoundTag) {
        fuelTime = data.getInt(FUEL_TIME_KEY, 0)
        fuelSupply = data.getInt(FUEL_SUPPLY_KEY, 0)
    }

    companion object {
        const val INGREDIENT_SLOT = 3
        const val FUEL_SLOT = 21
        const val OUTPUT_SLOT = 15
        private const val FLAME_SLOT = 12
        private const val ARROW_SLOT = 13
        private const val SOUND_INTERVAL = 40
        private const val FUEL_TIME_KEY = "fuel_time"
        private const val FUEL_SUPPLY_KEY = "fuel_supply"

        private val LAYOUT = StationLayout(
            size = 27,
            ingredientSlots = listOf(INGREDIENT_SLOT),
            extraSlot = FUEL_SLOT,
            outputSlot = OUTPUT_SLOT,
            indicatorSlot = FLAME_SLOT,
            indicatorModel = "ui/freezer_burn_flame",
            arrowSlot = ARROW_SLOT,
            arrowModel = "ui/progress_arrow_freezer",
        )

        /** How many ticks one of an item keeps a freezer running. */
        private fun fuelIn(item: ItemStack): Int =
            item.persistentDataContainer.getOrDefault(ItemService.FREEZER_FUEL_KEY, PersistentDataType.INTEGER, 0)
    }
}
