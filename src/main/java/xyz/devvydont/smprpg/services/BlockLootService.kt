package xyz.devvydont.smprpg.services

import net.momirealms.craftengine.bukkit.api.event.CraftEngineReloadEvent
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import xyz.devvydont.smprpg.block.BlockLootOverrideListener
import xyz.devvydont.smprpg.block.BlockLootRegistry
import xyz.devvydont.smprpg.lifecycle.Lifecycle

class BlockLootService : IService, Listener {

    override fun setup(lifecycle: Lifecycle) = lifecycle.listen(BlockLootOverrideListener())

    /** Custom blocks only exist once CraftEngine has loaded them. */
    @EventHandler
    @Suppress("unused")
    private fun onCraftEngineReload(event: CraftEngineReloadEvent) = BlockLootRegistry.registerBlockLoot()
}
