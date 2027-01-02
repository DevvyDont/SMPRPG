package xyz.devvydont.smprpg.listeners.block

import net.momirealms.craftengine.bukkit.api.CraftEngineBlocks
import net.momirealms.craftengine.bukkit.api.CraftEngineItems
import net.momirealms.craftengine.bukkit.util.ItemStackUtils
import org.bukkit.entity.FallingBlock
import org.bukkit.event.EventHandler
import xyz.devvydont.smprpg.events.block.AscendingBlockRegisterEvent
import xyz.devvydont.smprpg.lifecycle.Lifecycle
import xyz.devvydont.smprpg.lifecycle.LifecycleListener
import xyz.devvydont.smprpg.util.craftengine.CraftEngineHelpers
import xyz.devvydont.smprpg.util.time.TickTime

class AscendingBlockListener : LifecycleListener {
    /**
     * Tracks ascending blocks, and handles gravity overrides on them.
     */

    val ascendingBlocks = mutableSetOf<FallingBlock>()

    override fun onStart(lifecycle: Lifecycle) {
        lifecycle.every(TickTime.TICK) { moveBlocks() }
    }

    private fun moveBlocks() {
        val blockIterMap = ascendingBlocks.toMutableSet()
        for (block in blockIterMap) {
            // Kill any blocks that float too high up (they met Icarus)
            if (block.y > 768) {
                ascendingBlocks.remove(block)
                block.remove()
            }
            val newVec =  block.velocity.clone()
            newVec.y += GRAVITY_CONSTANT
            if (newVec.y > TERMINAL_VELOCITY)
                newVec.y = TERMINAL_VELOCITY
            block.velocity = newVec

            val locationAbove = block.location.clone()
            locationAbove.y = locationAbove.y + 1
            val blockAbove = block.world.getBlockAt(locationAbove)
            if (!blockAbove.isReplaceable) {
                // Remove the block from our tracker, its logic is concluded.
                ascendingBlocks.remove(block)
                block.remove()
                // Now we need to place our "block" here.
                if (block.world.getBlockAt(block.location).isReplaceable) {
                    CraftEngineBlocks.place(
                        block.location,
                        CraftEngineBlocks.getCustomBlockState(block.blockData)!!,
                        false
                    )
                }
                else {
                    val item = ItemStackUtils.getBukkitStack(CraftEngineItems.byId(CraftEngineHelpers.getBlockKey(block.blockState)!!)!!)
                    block.world.dropItemNaturally(block.location, item)
                }
            }
        }
    }

    @EventHandler
    @Suppress("unused")
    private fun onVaultInteract(event: AscendingBlockRegisterEvent) {
        if (event.fallingBlock in ascendingBlocks) return
        ascendingBlocks.add(event.fallingBlock)
    }

    companion object {
        /**
         * Falling blocks, for whatever reason, accelerate at 0.5x standard gravity.
         * However, since we want to counteract this force, we will double it
         * Terminal Velocity will stay at the 0.5x value though.
         */

        const val GRAVITY_CONSTANT = 0.0784  // Other entities are .08 m/s^2/tick ~(32 m/s^2), then we precompute the drag coefficient for 0.0784 m/s^2/tick
        const val TERMINAL_VELOCITY = 1.96  // Other entities are 3.92 m/tick
        const val SNAP_FACTOR = 0.1  // How close we need to be to the block before we can finalize our land
    }
}
