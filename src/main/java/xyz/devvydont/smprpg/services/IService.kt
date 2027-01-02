package xyz.devvydont.smprpg.services

import xyz.devvydont.smprpg.lifecycle.Lifecycle

/**
 * An interface that the backbones of the plugin utilize. A service represents a singleton that provides core
 * plugin functionality that is meant for other services and listeners to call. These instances are meant to be
 * tightly coupled, so treat any public methods in a service like contracts.
 *
 * Services that implement [org.bukkit.event.Listener] are registered automatically.
 */
interface IService {

    /**
     * Starts the service. All other services exist by now, so `SMPRPG.getService()` is safe to call, but services that
     * come later in the list are not set up yet.
     * @param lifecycle Start listeners and timers with this, so that they stop with the service. Use
     * [Lifecycle.onClose] for any other cleanup.
     * @throws RuntimeException If the service can't start. This stops the plugin from starting.
     */
    fun setup(lifecycle: Lifecycle)
}
