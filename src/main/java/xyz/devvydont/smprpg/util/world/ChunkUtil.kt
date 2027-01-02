package xyz.devvydont.smprpg.util.world

import org.bukkit.Chunk
import org.bukkit.Location
import org.bukkit.NamespacedKey
import org.bukkit.block.Block
import org.bukkit.block.BlockState
import org.bukkit.persistence.PersistentDataType

/**
 * Remembers which blocks were placed by players, so that breaking them doesn't award experience or extra drops.
 * The positions are saved in the chunk, since a block itself can't store data and the marks have to survive a restart.
 */
object ChunkUtil {

    private val INVALID_BLOCKS_KEY = NamespacedKey("smprpg", "skill_invalid_blocks")
    private const val CHUNK_COORDINATE_BITS = 4
    private const val CHUNK_COORDINATE_MASK = 15

    /** Marks a block as unable to award experience. This happens when a player places it. */
    @JvmStatic
    fun markBlockSkillInvalid(block: Block) {
        val marked = markedPositions(block.chunk)
        val position = pack(block.x, block.y, block.z)
        if (position !in marked)
            save(block.chunk, marked + position)
    }

    /** Marks a block as able to award experience again. */
    @JvmStatic
    fun markBlockSkillValid(block: Block) {
        val marked = markedPositions(block.chunk)
        val position = pack(block.x, block.y, block.z)
        if (position in marked)
            save(block.chunk, marked.filter { it != position }.toIntArray())
    }

    @JvmStatic
    fun isBlockSkillInvalid(block: Block): Boolean = isMarked(block.location)

    @JvmStatic
    fun isBlockSkillInvalid(block: BlockState): Boolean = isMarked(block.location)

    private fun isMarked(location: Location): Boolean =
        pack(location.blockX, location.blockY, location.blockZ) in markedPositions(location.chunk)

    private fun markedPositions(chunk: Chunk): IntArray =
        chunk.persistentDataContainer.get(INVALID_BLOCKS_KEY, PersistentDataType.INTEGER_ARRAY) ?: IntArray(0)

    private fun save(chunk: Chunk, marked: IntArray) {
        if (marked.isEmpty())
            chunk.persistentDataContainer.remove(INVALID_BLOCKS_KEY)
        else
            chunk.persistentDataContainer.set(INVALID_BLOCKS_KEY, PersistentDataType.INTEGER_ARRAY, marked)
    }

    /** Fits a position within its chunk into one number: the height, followed by 4 bits each for z and x. */
    private fun pack(x: Int, y: Int, z: Int): Int =
        (y shl 2 * CHUNK_COORDINATE_BITS) or
            (z and CHUNK_COORDINATE_MASK shl CHUNK_COORDINATE_BITS) or
            (x and CHUNK_COORDINATE_MASK)
}
