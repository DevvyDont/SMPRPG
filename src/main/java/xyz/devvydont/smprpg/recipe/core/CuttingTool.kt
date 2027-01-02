package xyz.devvydont.smprpg.recipe.core

import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.items.ItemClassification
import xyz.devvydont.smprpg.services.ItemService

/**
 * What a cutting board recipe has to be cut with.
 *
 * @property id What recipe files call this tool.
 * @property label What players call this tool, with its article.
 * @property icon How the recipe browser shows this tool.
 */
enum class CuttingTool(val id: String, val label: String, val icon: Material, private vararg val classifications: ItemClassification) {
    KNIFE("knives", "a Knife", Material.IRON_SWORD, ItemClassification.KNIFE),
    AXE("axes", "an Axe", Material.IRON_AXE, ItemClassification.AXE, ItemClassification.HATCHET),
    SHOVEL("shovels", "a Shovel", Material.IRON_SHOVEL, ItemClassification.SHOVEL);

    fun matches(item: ItemStack): Boolean = !item.isEmpty && ItemService.blueprint(item).itemClassification in classifications

    companion object {
        /** The tool with an [id], or null if there is none. */
        fun of(id: String): CuttingTool? = entries.find { it.id.equals(id, ignoreCase = true) }
    }
}
