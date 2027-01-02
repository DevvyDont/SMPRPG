package xyz.devvydont.smprpg.block.entity

import io.papermc.paper.datacomponent.item.CustomModelData
import net.kyori.adventure.text.format.NamedTextColor
import net.momirealms.craftengine.bukkit.api.BukkitAdaptor
import net.momirealms.craftengine.core.block.entity.BlockEntity
import net.momirealms.craftengine.core.util.Key
import net.momirealms.craftengine.libraries.nbt.CompoundTag
import org.bukkit.Bukkit
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.block.data.type.Furnace
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.events.skills.SkillExperienceGainEvent
import xyz.devvydont.smprpg.recipe.core.CookingPotRecipe
import xyz.devvydont.smprpg.recipe.core.RecipeRegistry
import xyz.devvydont.smprpg.recipe.core.RecipeStationType
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.services.RecipeService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import java.util.UUID

/** Cooks several ingredients into a dish while the block below is hot. Some dishes are served in something, like a bowl. */
@Suppress("UnstableApiUsage")
class CookingPotBlockEntityController(blockEntity: BlockEntity) :
    StationBlockEntityController<CookingPotRecipe>(blockEntity, "smprpg:cooking_pot", LAYOUT) {

    /** Progress per tick, which is 0 while nothing heats the pot. Unknown until the first tick, when the world is ready. */
    private var heat: Int? = null
    private var boilingTime = 0

    /** Whoever opened the pot first receives the experience for everything it cooks. */
    private var boundPlayer: UUID? = null

    override val decay = 2

    /** The ingredients must be exactly those of the recipe, with enough of each. */
    override fun findRecipe(registry: RecipeRegistry): CookingPotRecipe? {
        val items = INGREDIENT_SLOTS.mapNotNull { inventory.getItem(it) }
        if (items.isEmpty())
            return null

        val itemService = SMPRPG.getService(ItemService::class.java)
        val amounts = items.groupingBy { itemService.getIdentifier(it) }.fold(0) { sum, item -> sum + item.amount }
        val plating = inventory.getItem(PLATING_SLOT)
        return recipesIn(registry).firstOrNull { hasIngredients(it, amounts) && hasPlating(it, plating) }
    }

    private fun hasIngredients(recipe: CookingPotRecipe, amounts: Map<String, Int>): Boolean {
        val needed = recipe.ingredients.groupingBy { it.identifier.asString() }.fold(0) { sum, item -> sum + item.amount }
        return needed.keys == amounts.keys && needed.all { (identifier, amount) -> amounts.getValue(identifier) >= amount }
    }

    private fun hasPlating(recipe: CookingPotRecipe, plating: ItemStack?): Boolean =
        recipe.plating == null || (plating != null && recipe.plating.matches(plating))

    override fun timeOf(recipe: CookingPotRecipe) = recipe.time

    override fun isExtraItem(item: ItemStack): Boolean =
        recipesIn(SMPRPG.getService(RecipeService::class.java).getRegistry()).any { it.plating?.matches(item) == true }

    override fun work(): Int = heat ?: 0

    override fun consumeIngredients(recipe: CookingPotRecipe) {
        for (ingredient in recipe.ingredients) {
            var remaining = ingredient.amount
            for (slot in INGREDIENT_SLOTS) {
                val item = inventory.getItem(slot) ?: continue
                if (!ingredient.matchesType(item))
                    continue

                val taken = remaining.coerceAtMost(item.amount)
                consume(slot, taken)
                remaining -= taken
            }
        }
        if (recipe.plating != null)
            consume(PLATING_SLOT, 1)
    }

    override fun onRecipeFinished(recipe: CookingPotRecipe) {
        val player = boundPlayer?.let { Bukkit.getPlayer(it) } ?: return
        recipe.rewards.grant(player, SkillExperienceGainEvent.ExperienceSource.COOK)
    }

    override fun onTick() {
        val currentHeat = heat ?: updateHeat()
        if (currentHeat == 0)
            return

        boilingTime++
        if (boilingTime % BUBBLE_INTERVAL == 0) {
            world.spawnParticle(Particle.BUBBLE, locationAt(WATER_HEIGHT), 3, 0.0625, 0.0, 0.0625, 0.5)
            world.spawnParticle(Particle.BUBBLE_POP, locationAt(WATER_HEIGHT), 1, 0.0625, 0.0, 0.0625, 0.05)
        }
        if (boilingTime % SOUND_INTERVAL == 0)
            world.playSound(locationAt(0.0), Sound.BLOCK_BUBBLE_COLUMN_UPWARDS_AMBIENT, 0.5f, 2.0f)
    }

    /** Checks the block below the pot again. Lit furnaces cook faster than other heat sources. */
    fun updateHeat(): Int {
        val below = world.getBlockAt(blockEntity.pos.x, blockEntity.pos.y - 1, blockEntity.pos.z)
        val data = below.blockData
        val newHeat = when {
            data is Furnace -> if (data.isLit) FURNACE_HEAT else 0
            BukkitAdaptor.adapt(below).blockState().hasTag(HEAT_SOURCE_TAG) -> 1
            else -> 0
        }
        heat = newHeat
        return newHeat
    }

    override fun indicator(): CustomModelData =
        CustomModelData.customModelData().addString(if (work() > 0) "on" else "off").build()

    override fun onOpened(player: Player) {
        if (boundPlayer != null)
            return

        boundPlayer = player.uniqueId
        markChanged()
        player.sendMessage(ComponentUtils.success(ComponentUtils.create("This cooking pot has been bound to you for skill XP gain.", NamedTextColor.GRAY)))
    }

    override fun saveExtraData(data: CompoundTag) {
        boundPlayer?.let { data.putUUID(BOUND_PLAYER_KEY, it) }
    }

    override fun loadExtraData(data: CompoundTag) {
        boundPlayer = data.getUUID(BOUND_PLAYER_KEY)
    }

    companion object {
        val INGREDIENT_SLOTS = listOf(1, 2, 3, 10, 11, 12)
        const val OUTPUT_SLOT = 15
        const val PLATING_SLOT = 33
        private const val FLAME_SLOT = 20
        private const val ARROW_SLOT = 13
        private const val FURNACE_HEAT = 4
        private const val BUBBLE_INTERVAL = 4
        private const val SOUND_INTERVAL = 40
        private const val WATER_HEIGHT = 0.625
        private const val BOUND_PLAYER_KEY = "bound_player"
        private val HEAT_SOURCE_TAG: Key = Key.of("smprpg:cooking_pot_heat_sources")

        private val LAYOUT = StationLayout(
            size = 36,
            ingredientSlots = INGREDIENT_SLOTS,
            extraSlot = PLATING_SLOT,
            outputSlot = OUTPUT_SLOT,
            indicatorSlot = FLAME_SLOT,
            indicatorModel = "ui/pot_flame",
            arrowSlot = ARROW_SLOT,
            arrowModel = "ui/progress_arrow",
        )

        private fun recipesIn(registry: RecipeRegistry): List<CookingPotRecipe> =
            registry.byStation(RecipeStationType.COOKING_POT).filterIsInstance<CookingPotRecipe>()
    }
}
