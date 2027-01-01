package xyz.devvydont.smprpg.hooks

import org.bukkit.Bukkit
import org.bukkit.block.Block
import org.bukkit.entity.Player

/**
 * Asks region plugins for permission, and allows everything if none is installed. Kept apart from [WorldGuardHook] because
 * that class can only be loaded when WorldGuard is present.
 */
object RegionProtection {

    private const val WORLDGUARD_PLUGIN = "WorldGuard"

    fun canBreak(block: Block, player: Player): Boolean {
        if (!Bukkit.getPluginManager().isPluginEnabled(WORLDGUARD_PLUGIN))
            return true

        return WorldGuardHook.isLocationBreakable(block.location, player)
    }
}
