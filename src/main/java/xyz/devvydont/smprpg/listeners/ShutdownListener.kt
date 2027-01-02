package xyz.devvydont.smprpg.listeners

import net.momirealms.craftengine.bukkit.world.BukkitWorldManager
import org.bukkit.Bukkit
import org.bukkit.event.EventHandler
import org.bukkit.event.server.PluginDisableEvent
import xyz.devvydont.smprpg.SMPRPG.Companion.plugin
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.util.listeners.ToggleableListener

/**
 * Returns and saves items while the server is stopping. This can't happen in onDisable: by then the plugin no longer
 * receives events, so closing a menu wouldn't hand its items back, and CraftEngine may fail to save station contents
 * once it is disabled itself. This event is the last moment when both still work.
 */
class ShutdownListener : ToggleableListener() {

    @EventHandler
    @Suppress("unused")
    private fun onPluginDisabled(event: PluginDisableEvent) {
        if (event.plugin != plugin)
            return

        MenuBase.closeMatching { true }
        for (world in Bukkit.getWorlds())
            BukkitWorldManager.instance().getStorageWorld(world)?.saveChunks()
    }
}
