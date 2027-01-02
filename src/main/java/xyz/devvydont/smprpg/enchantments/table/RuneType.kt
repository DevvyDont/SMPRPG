package xyz.devvydont.smprpg.enchantments.table

import org.bukkit.block.Block
import xyz.devvydont.smprpg.block.CraftEngineBlockEnums
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.util.craftengine.CraftEngineHelpers

/** The runes that change how an enchanting table works when they are placed below it. */
enum class RuneType(private val block: CraftEngineBlockEnums, val item: CustomItemType) {
    BLANK(CraftEngineBlockEnums.RUNE_BLANK, CustomItemType.RUNE_BLANK),
    POTENTIAL(CraftEngineBlockEnums.RUNE_POTENTIAL, CustomItemType.RUNE_POTENTIAL),
    AMBITION(CraftEngineBlockEnums.RUNE_AMBITION, CustomItemType.RUNE_AMBITION),
    MEMORIZATION(CraftEngineBlockEnums.RUNE_MEMORIZATION, CustomItemType.RUNE_MEMORIZATION),
    GREED(CraftEngineBlockEnums.RUNE_GREED, CustomItemType.RUNE_GREED),
    INSIGHT(CraftEngineBlockEnums.RUNE_INSIGHT, CustomItemType.RUNE_INSIGHT),
    FORTUITY(CraftEngineBlockEnums.RUNE_FORTUITY, CustomItemType.RUNE_FORTUITY),
    DIVINITY(CraftEngineBlockEnums.RUNE_DIVINITY, CustomItemType.RUNE_DIVINITY);

    companion object {
        fun of(block: Block): RuneType? {
            val key = CraftEngineHelpers.getBlockKey(block) ?: return null
            return entries.find { it.block.key == key }
        }
    }
}
