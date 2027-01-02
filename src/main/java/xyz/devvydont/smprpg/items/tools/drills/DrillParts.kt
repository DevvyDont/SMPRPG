package xyz.devvydont.smprpg.items.tools.drills

import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.items.attribute.AdditiveAttributeEntry
import xyz.devvydont.smprpg.items.attribute.AttributeEntry
import xyz.devvydont.smprpg.items.interfaces.IModularToolComponent
import xyz.devvydont.smprpg.items.interfaces.ISkillRequirement
import xyz.devvydont.smprpg.items.tools.ToolSetAttributeItem
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.skills.SkillType
import xyz.devvydont.smprpg.util.items.ToolStats

/** How much better a drill part is than the pickaxe of the same material. */
private const val DRILL_PART_MULTIPLIER = 1.5

/**
 * The materials that drill parts are made of. Each one has a head and a base, whose item types are named after it.
 * Drills are unfinished, so their lines in [CustomItemType] are still commented out.
 */
enum class DrillMaterial(val displayName: String, val stats: ToolStats, val ingot: CustomItemType) {
    ROSE_GOLD("Rose Gold", ToolStats.ROSE_GOLD, CustomItemType.ROSE_GOLD_INGOT),
    STEEL("Steel", ToolStats.STEEL, CustomItemType.STEEL_INGOT),
    MITHRIL("Mithril", ToolStats.MITHRIL, CustomItemType.MITHRIL_INGOT),
    TITANIUM("Titanium", ToolStats.TITANIUM, CustomItemType.TITANIUM_INGOT),
    ADAMANTIUM("Adamantium", ToolStats.ADAMANTIUM, CustomItemType.ADAMANTIUM_INGOT),
    TUNGSTEN("Tungsten", ToolStats.TUNGSTEN, CustomItemType.TUNGSTEN_INGOT),
    COBALT("Cobalt", ToolStats.COBALT, CustomItemType.COBALT_INGOT),
    ORICHALCUM("Orichalcum", ToolStats.ORICHALCUM, CustomItemType.ORICHALCUM_INGOT),
    PLATINUM("Platinum", ToolStats.PLATINUM, CustomItemType.PLATINUM_INGOT),
    PALLADIUM("Palladium", ToolStats.PALLADIUM, CustomItemType.PALLADIUM_INGOT),
    AETHERIUM("Aetherium", ToolStats.AETHERIUM, CustomItemType.AETHERIUM_INGOT);

    companion object {
        fun of(part: CustomItemType): DrillMaterial = entries.first { part.name.startsWith("${it.name}_DRILL_") }
    }
}

/** A part that can be put in a drill. Its stats only count once it is. */
abstract class DrillPart(itemService: ItemService, type: CustomItemType) :
    ToolSetAttributeItem(itemService, type), IModularToolComponent, ISkillRequirement {

    protected val material: DrillMaterial = DrillMaterial.of(type)

    override val toolStats: ToolStats get() = material.stats

    override val skillRequirements: MutableMap<SkillType, Int>
        get() = mutableMapOf(SkillType.MINING to toolStats.skillReqLevel)

    override fun getCraftingMaterial(): ItemStack = itemService.getCustomItem(material.ingot)

    override fun getComponentPrefix(): String = material.displayName

    override fun getAttrKey(): String = type.key
}

/** Decides what a drill can mine, and how fast. */
class DrillHead(itemService: ItemService, type: CustomItemType) : DrillPart(itemService, type) {

    override fun getAttributes(): MutableCollection<AttributeEntry?> = mutableListOf(
        AdditiveAttributeEntry(AttributeWrapper.MINING_SPEED, toolStats.speed * DRILL_PART_MULTIPLIER, attrKey),
        AdditiveAttributeEntry(AttributeWrapper.MINING_POWER, toolStats.miningPower.toDouble(), attrKey),
    )
}

/** Gives a drill fortune. Mithril and rose gold also trade it against breaking power. */
class DrillBase(itemService: ItemService, type: CustomItemType) : DrillPart(itemService, type) {

    private val fortune get() =
        AdditiveAttributeEntry(AttributeWrapper.MINING_FORTUNE, toolStats.fortune * DRILL_PART_MULTIPLIER, attrKey)

    override fun getAttributes(): MutableCollection<AttributeEntry?> = when (material) {
        DrillMaterial.MITHRIL -> mutableListOf(AdditiveAttributeEntry(AttributeWrapper.MINING_POWER, 1.0, attrKey))
        DrillMaterial.ROSE_GOLD -> mutableListOf(fortune, AdditiveAttributeEntry(AttributeWrapper.MINING_POWER, -1.0, attrKey))
        else -> mutableListOf(fortune)
    }
}
