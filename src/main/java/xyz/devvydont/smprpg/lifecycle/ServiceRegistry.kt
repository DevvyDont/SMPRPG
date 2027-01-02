package xyz.devvydont.smprpg.lifecycle

import org.bukkit.event.Listener
import org.bukkit.plugin.Plugin
import xyz.devvydont.smprpg.services.IService

/**
 * Starts services in the order they were added, and stops them in the opposite order.
 *
 * Services can be looked up from the moment they are added until long after they have stopped, because cleaning up one
 * service can need another.
 */
class ServiceRegistry(private val plugin: Plugin) : AutoCloseable {

    private val services = LinkedHashMap<Class<out IService>, IService>()
    private val started = ArrayDeque<Lifecycle>()

    fun add(service: IService) {
        val previous = services.put(service.javaClass, service)
        check(previous == null) { "${service.javaClass.simpleName} was added twice" }
    }

    fun <T : IService> get(type: Class<T>): T {
        val service = services[type]
            ?: throw IllegalStateException("${type.simpleName} doesn't exist. Did you forget to add it in SMPRPG.onEnable()?")
        return type.cast(service)
    }

    /** Services that listen to events start doing so after their setup. */
    fun start() {
        for (service in services.values) {
            val name = service.javaClass.simpleName
            val lifecycle = Lifecycle(plugin, name)
            // Added first, so that a service that fails halfway through its setup is cleaned up too.
            started.addLast(lifecycle)
            service.setup(lifecycle)
            if (service is Listener)
                lifecycle.listen(service)
            plugin.logger.info("Started $name")
        }
    }

    override fun close() {
        while (started.isNotEmpty())
            started.removeLast().close()
    }
}
