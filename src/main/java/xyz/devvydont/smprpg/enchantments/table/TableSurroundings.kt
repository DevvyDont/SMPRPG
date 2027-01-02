package xyz.devvydont.smprpg.enchantments.table

import org.bukkit.Material
import org.bukkit.block.Block

/**
 * The bookshelves and runes around an enchanting table.
 * @property runes The 3x3 blocks below the table, row by row, with null where there is no rune.
 */
class TableSurroundings(val shelfPower: Int, val runes: List<RuneType?>) {

    val bonuses = TableBonuses(
        potential = count(RuneType.POTENTIAL),
        ambition = count(RuneType.AMBITION),
        memorization = count(RuneType.MEMORIZATION),
        greed = count(RuneType.GREED),
        insight = count(RuneType.INSIGHT),
        fortuity = count(RuneType.FORTUITY),
        divinity = runes.count { it == RuneType.DIVINITY },
    )

    /** The rune directly below the table counts twice. Divinity doesn't use this, because blessings need several runes. */
    private fun count(type: RuneType): Int {
        val extra = if (runes.getOrNull(CENTER_RUNE) == type) 1 else 0
        return runes.count { it == type } + extra
    }

    companion object {
        /** The index in [runes] of the block directly below the table. */
        const val CENTER_RUNE = 4

        private val RUNE_OFFSETS = -1..1
        private val SHELF_OFFSETS = -7..7
        private val SHELF_HEIGHTS = 0..7

        fun scan(table: Block) = TableSurroundings(
            shelfPower = countShelves(table),
            runes = RUNE_OFFSETS.flatMap { z -> RUNE_OFFSETS.map { x -> RuneType.of(table.getRelative(x, -1, z)) } },
        )

        private fun countShelves(table: Block): Int = SHELF_HEIGHTS.sumOf { y ->
            SHELF_OFFSETS.sumOf { x ->
                SHELF_OFFSETS.count { z -> table.getRelative(x, y, z).type == Material.BOOKSHELF }
            }
        }
    }
}
