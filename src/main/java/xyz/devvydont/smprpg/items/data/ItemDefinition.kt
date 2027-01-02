package xyz.devvydont.smprpg.items.data

import net.kyori.adventure.key.Key
import org.bukkit.attribute.AttributeModifier
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.items.ItemClassification
import xyz.devvydont.smprpg.items.attribute.AttributeEntry
import xyz.devvydont.smprpg.recipe.core.ItemIdentifier
import xyz.devvydont.smprpg.skills.SkillType

/** One piece of equipment as described by an item file. See `docs/adding-content.md` for the format. */
data class ItemDefinition(
    val id: String,
    val basics: ItemBasics,
    val classification: ItemClassification,
    /** How the item looks in an inventory and in hand. Without one it looks like its material. */
    val model: Key?,
    /** How armor looks on a player. */
    val wornModel: Key?,
    val powerRating: Int,
    val durability: Int,
    val repairWith: List<ItemIdentifier>,
    val requirements: Map<SkillType, Int>,
    val stats: List<ItemStat>,
    /** How a spear charges. Null for everything else. */
    val spear: SpearDefinition?,
)

data class ItemStat(val attribute: AttributeWrapper, val amount: Double, val operation: AttributeModifier.Operation) {

    fun toEntry(): AttributeEntry = AttributeEntry(attribute, amount, operation)
}

/** How a spear charges. Each effect only works for a number of ticks after the charge starts, and above a speed. */
data class SpearDefinition(
    val delay: Int,
    val damageMultiplier: Float,
    val dismountTicks: Int,
    val dismountSpeed: Float,
    val knockbackTicks: Int,
    val damageTicks: Int,
)
