package xyz.devvydont.smprpg.listeners.block

import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks
import net.momirealms.craftengine.core.util.Key as CEKey
import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.block.Block
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.block.BlockBreakEvent
import org.bukkit.event.server.ServerLoadEvent
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.SMPRPG.Companion.plugin
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.block.CraftEngineBlockEnums
import xyz.devvydont.smprpg.events.skills.SkillExperienceGainEvent
import xyz.devvydont.smprpg.hooks.RegionProtection
import xyz.devvydont.smprpg.services.AttributeService.Companion.instance
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.skills.listeners.ForagingExperienceListener.Companion.getBaseExperienceForBlock
import xyz.devvydont.smprpg.util.craftengine.CraftEngineHelpers
import xyz.devvydont.smprpg.util.listeners.ToggleableListener
import xyz.devvydont.smprpg.util.world.ChunkUtil

class MultiBlockBreakListener : ToggleableListener() {
    /** Finds up to [limit] logs of the same tree, closest to [origin] first. */
    private fun findConnectedLogs(origin: Block, limit: Int, player: Player): Set<Block> {
        val found = LinkedHashSet<Block>()
        val checked = hashSetOf(origin)
        val toVisit = ArrayDeque(listOf(origin))
        while (toVisit.isNotEmpty()) {
            val current = toVisit.removeFirst()
            for (neighbor in getNeighbors(current)) {
                if (found.size >= limit)
                    return found

                if (!checked.add(neighbor) || !isSameWood(current, neighbor))
                    continue

                if (ChunkUtil.isBlockSkillInvalid(neighbor) || !RegionProtection.canBreak(neighbor, player))
                    continue

                found.add(neighbor)
                toVisit.add(neighbor)
            }
        }
        return found
    }

    /** The 26 blocks that touch a block, including diagonally. */
    private fun getNeighbors(block: Block): List<Block> {
        val offsets = -1..1
        return offsets.flatMap { y -> offsets.flatMap { x -> offsets.map { z -> block.getRelative(x, y, z) } } }
            .filter { it != block }
    }

    private fun isSameWood(block: Block, other: Block): Boolean {
        val type = getWoodType(block)
        val otherType = getWoodType(other)
        return type == otherType || FUZZY_BLOCKS[type]?.contains(otherType) == true
    }

    /** The key of a custom block, or the material of a vanilla one. */
    private fun getWoodType(block: Block): Any? =
        if (CraftEngineBlocks.isCustomBlock(block)) CraftEngineHelpers.getBlockKey(block) else block.type

    // Runs last, so nothing is chopped when another plugin protects the first log.
    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    @Suppress("unused")
    private fun onLogBreak(event: BlockBreakEvent) {
        val woodType = getWoodType(event.block)
        if (woodType !in MULTI_BREAK_LOGS && woodType !in CUSTOM_MULTI_BREAK_LOGS)
            return

        val player = event.player
        val extraLogs = instance.getOrCreateAttribute(player, AttributeWrapper.LUMBERING).getValue().toInt()
        for ((index, block) in findConnectedLogs(event.block, extraLogs, player).withIndex()) {
            Bukkit.getScheduler().runTaskLater(plugin, Runnable { chop(block, player) }, FIRST_CHOP_DELAY_TICKS + index)
        }
    }

    private fun chop(block: Block, player: Player) {
        val experience = getBaseExperienceForBlock(block)
        if (experience <= 0)
            return

        block.breakNaturally(player.equipment.itemInMainHand, true, true)
        SMPRPG.getService(EntityService::class.java).getPlayerInstance(player)
            .woodcuttingSkill
            .addExperience(experience, SkillExperienceGainEvent.ExperienceSource.WOODCUTTING)
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    @Suppress("unused")
    fun registerFuzzyMaterials(event: ServerLoadEvent) {
        initFuzzyBlocks()
    }

    companion object {
        private const val FIRST_CHOP_DELAY_TICKS = 2L

        val MULTI_BREAK_LOGS: MutableSet<Material> = mutableSetOf<Material>(
            Material.OAK_LOG,
            Material.OAK_WOOD,
            Material.BIRCH_LOG,
            Material.BIRCH_WOOD,
            Material.SPRUCE_LOG,
            Material.SPRUCE_WOOD,
            Material.JUNGLE_LOG,
            Material.JUNGLE_WOOD,
            Material.DARK_OAK_LOG,
            Material.DARK_OAK_WOOD,
            Material.ACACIA_LOG,
            Material.ACACIA_WOOD,
            Material.MANGROVE_LOG,
            Material.MANGROVE_WOOD,
            Material.CHERRY_LOG,
            Material.CHERRY_WOOD,
            Material.PALE_OAK_LOG,
            Material.PALE_OAK_WOOD,
            Material.CRIMSON_STEM,
            Material.CRIMSON_HYPHAE,
            Material.WARPED_STEM,
            Material.WARPED_HYPHAE
        )

        val CUSTOM_MULTI_BREAK_LOGS: MutableSet<CEKey> = mutableSetOf(
            CraftEngineBlockEnums.SKYROOT_LOG.key,
            CraftEngineBlockEnums.SKYROOT_WOOD.key,
            CraftEngineBlockEnums.GOLDEN_OAK_LOG.key,
            CraftEngineBlockEnums.GOLDEN_OAK_WOOD.key,
            CraftEngineBlockEnums.BINARY_LOG.key,
            CraftEngineBlockEnums.BINARY_WOOD.key
        )

        val FUZZY_BLOCKS: HashMap<Any, MutableSet<Any>> = HashMap<Any, MutableSet<Any>>()

        fun initFuzzyBlocks() {
            FUZZY_BLOCKS.put(Material.OAK_LOG, mutableSetOf(Material.OAK_LOG, Material.OAK_WOOD))
            FUZZY_BLOCKS.put(Material.OAK_WOOD, mutableSetOf(Material.OAK_LOG, Material.OAK_WOOD))
            FUZZY_BLOCKS.put(Material.BIRCH_LOG, mutableSetOf(Material.BIRCH_LOG, Material.BIRCH_WOOD))
            FUZZY_BLOCKS.put(Material.BIRCH_WOOD, mutableSetOf(Material.BIRCH_LOG, Material.BIRCH_WOOD))
            FUZZY_BLOCKS.put(Material.SPRUCE_LOG, mutableSetOf(Material.SPRUCE_LOG, Material.SPRUCE_WOOD))
            FUZZY_BLOCKS.put(Material.SPRUCE_WOOD, mutableSetOf(Material.SPRUCE_LOG, Material.SPRUCE_WOOD))
            FUZZY_BLOCKS.put(Material.JUNGLE_LOG, mutableSetOf(Material.JUNGLE_LOG, Material.JUNGLE_WOOD))
            FUZZY_BLOCKS.put(Material.JUNGLE_WOOD, mutableSetOf(Material.JUNGLE_LOG, Material.JUNGLE_WOOD))
            FUZZY_BLOCKS.put(Material.ACACIA_LOG, mutableSetOf(Material.ACACIA_LOG, Material.ACACIA_WOOD))
            FUZZY_BLOCKS.put(Material.ACACIA_WOOD, mutableSetOf(Material.ACACIA_LOG, Material.ACACIA_WOOD))
            FUZZY_BLOCKS.put(Material.DARK_OAK_LOG, mutableSetOf(Material.DARK_OAK_LOG, Material.DARK_OAK_WOOD))
            FUZZY_BLOCKS.put(Material.DARK_OAK_WOOD, mutableSetOf(Material.DARK_OAK_LOG, Material.DARK_OAK_WOOD))
            FUZZY_BLOCKS.put(Material.CHERRY_LOG, mutableSetOf(Material.CHERRY_LOG, Material.CHERRY_WOOD))
            FUZZY_BLOCKS.put(Material.CHERRY_WOOD, mutableSetOf(Material.CHERRY_LOG, Material.CHERRY_WOOD))
            FUZZY_BLOCKS.put(Material.MANGROVE_LOG, mutableSetOf(Material.MANGROVE_LOG, Material.MANGROVE_WOOD))
            FUZZY_BLOCKS.put(Material.MANGROVE_WOOD, mutableSetOf(Material.MANGROVE_LOG, Material.MANGROVE_WOOD))
            FUZZY_BLOCKS.put(Material.PALE_OAK_LOG, mutableSetOf(Material.PALE_OAK_LOG, Material.PALE_OAK_WOOD))
            FUZZY_BLOCKS.put(Material.PALE_OAK_WOOD, mutableSetOf(Material.PALE_OAK_LOG, Material.PALE_OAK_WOOD))
            FUZZY_BLOCKS.put(Material.CRIMSON_STEM, mutableSetOf(Material.CRIMSON_STEM, Material.CRIMSON_HYPHAE))
            FUZZY_BLOCKS.put(Material.CRIMSON_HYPHAE, mutableSetOf(Material.CRIMSON_STEM, Material.CRIMSON_HYPHAE))
            FUZZY_BLOCKS.put(Material.WARPED_STEM, mutableSetOf(Material.WARPED_STEM, Material.WARPED_HYPHAE))
            FUZZY_BLOCKS.put(Material.WARPED_HYPHAE, mutableSetOf(Material.WARPED_STEM, Material.WARPED_HYPHAE))
            FUZZY_BLOCKS.put(CraftEngineBlockEnums.SKYROOT_LOG.key, mutableSetOf(CraftEngineBlockEnums.SKYROOT_LOG.key, CraftEngineBlockEnums.SKYROOT_WOOD.key))
            FUZZY_BLOCKS.put(CraftEngineBlockEnums.SKYROOT_WOOD.key, mutableSetOf(CraftEngineBlockEnums.SKYROOT_LOG.key, CraftEngineBlockEnums.SKYROOT_WOOD.key))
            FUZZY_BLOCKS.put(CraftEngineBlockEnums.GOLDEN_OAK_LOG.key, mutableSetOf(CraftEngineBlockEnums.GOLDEN_OAK_LOG.key, CraftEngineBlockEnums.GOLDEN_OAK_WOOD.key))
            FUZZY_BLOCKS.put(CraftEngineBlockEnums.GOLDEN_OAK_WOOD.key, mutableSetOf(CraftEngineBlockEnums.GOLDEN_OAK_LOG.key, CraftEngineBlockEnums.GOLDEN_OAK_WOOD.key))
            FUZZY_BLOCKS.put(CraftEngineBlockEnums.BINARY_LOG.key, mutableSetOf(CraftEngineBlockEnums.BINARY_LOG.key, CraftEngineBlockEnums.BINARY_WOOD.key))
            FUZZY_BLOCKS.put(CraftEngineBlockEnums.BINARY_WOOD.key, mutableSetOf(CraftEngineBlockEnums.BINARY_LOG.key, CraftEngineBlockEnums.BINARY_WOOD.key))
        }
    }
}
