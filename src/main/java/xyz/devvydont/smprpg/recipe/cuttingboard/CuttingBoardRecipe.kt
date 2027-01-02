package xyz.devvydont.smprpg.recipe.cuttingboard

import org.bukkit.Keyed
import org.bukkit.NamespacedKey
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.Recipe
import xyz.devvydont.smprpg.recipe.core.CuttingTool

/** Shows a cutting board recipe in the recipe browser. The board itself uses [xyz.devvydont.smprpg.recipe.core.CuttingBoardRecipe]. */
class CuttingBoardRecipe(@JvmField val key: NamespacedKey, val input: ItemStack, val recipeResult: List<Pair<ItemStack, Double>>, val tool: CuttingTool) :
    Recipe, Keyed {

    override fun getKey() = key

    override fun getResult(): ItemStack {
        throw IllegalStateException("getResult should not be used on CuttingBoardRecipes. Use recipeResult instead.")
    }
}
