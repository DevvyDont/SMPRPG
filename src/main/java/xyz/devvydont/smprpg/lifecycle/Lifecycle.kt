package xyz.devvydont.smprpg.lifecycle

import org.bukkit.event.HandlerList
import org.bukkit.event.Listener
import org.bukkit.plugin.Plugin
import org.bukkit.scheduler.BukkitTask
import java.util.logging.Level

/**
 * Owns everything that a part of the plugin starts: listeners, timers, and anything else that needs cleaning up.
 *
 * Things are cleaned up in the opposite order of how they were started, so they can rely on whatever came before them. If
 * one of them fails, the rest are still cleaned up.
 *
 * Cleanup runs while the server disables the plugin. Bukkit doesn't accept new listeners or tasks by then.
 */
class Lifecycle(private val plugin: Plugin, private val name: String) : AutoCloseable {

    private val cleanups = ArrayDeque<Runnable>()
    private var isClosed = false

    /** Registers listeners until this closes, and starts those that need more than events. */
    fun listen(vararg listeners: Listener) {
        checkOpen()
        for (listener in listeners) {
            onClose { HandlerList.unregisterAll(listener) }
            plugin.server.pluginManager.registerEvents(listener, plugin)
            if (listener is LifecycleListener)
                listener.onStart(this)
        }
    }

    /** Like [listen], for content such as items and enchantments, where only some of them listen to events. */
    fun listenIfNeeded(content: Any) {
        if (content is Listener)
            listen(content)
    }

    /** Runs something on the main thread every [period] ticks until this closes. */
    @JvmOverloads
    fun every(period: Long, delay: Long = 0, action: Runnable): BukkitTask {
        checkOpen()
        val task = plugin.server.scheduler.runTaskTimer(plugin, action, delay, period)
        onClose { task.cancel() }
        return task
    }

    /** Runs something when this closes. Call this right after starting whatever needs the cleanup. */
    fun onClose(cleanup: Runnable) {
        checkOpen()
        cleanups.addLast(cleanup)
    }

    /** Like [onClose], for everything in a collection at that time. One that fails doesn't stop the others. */
    fun <T> onCloseForEach(items: () -> Collection<T>, cleanup: (T) -> Unit) = onClose {
        for (item in items().toList())
            runSafely { cleanup(item) }
    }

    override fun close() {
        isClosed = true
        while (cleanups.isNotEmpty())
            runSafely(cleanups.removeLast())
    }

    private fun runSafely(cleanup: Runnable) {
        try {
            cleanup.run()
        } catch (exception: Exception) { // Kotlin also lets checked ones through, such as a failed save.
            plugin.logger.log(Level.SEVERE, "$name could not clean up something. The rest is still cleaned up.", exception)
        }
    }

    private fun checkOpen() = check(!isClosed) { "$name has already stopped" }
}

/** A listener that needs more than events, such as a timer. */
interface LifecycleListener : Listener {

    /** Called once the events are registered. Anything started with [lifecycle] stops along with this listener. */
    fun onStart(lifecycle: Lifecycle)
}
