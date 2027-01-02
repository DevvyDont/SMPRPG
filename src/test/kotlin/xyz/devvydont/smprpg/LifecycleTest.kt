package xyz.devvydont.smprpg

import org.bukkit.plugin.Plugin
import org.junit.jupiter.api.assertThrows
import xyz.devvydont.smprpg.lifecycle.Lifecycle
import xyz.devvydont.smprpg.lifecycle.ServiceRegistry
import xyz.devvydont.smprpg.services.IService
import java.io.IOException
import java.lang.reflect.Proxy
import java.util.logging.Logger
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertSame

/** How services start and stop. Listeners and timers need a server, so the smoke test covers those. */
class LifecycleTest {

    private val events = mutableListOf<String>()

    /** Only has a logger, which is all that cleaning up needs. */
    private val plugin = Proxy.newProxyInstance(javaClass.classLoader, arrayOf(Plugin::class.java)) { _, method, _ ->
        if (method.name == "getLogger")
            Logger.getAnonymousLogger().apply { useParentHandlers = false }
        else
            throw UnsupportedOperationException(method.name)
    } as Plugin

    private inner class First : IService {
        override fun setup(lifecycle: Lifecycle) {
            events += "start first"
            lifecycle.onClose { events += "stop first" }
        }
    }

    private inner class Second : IService {
        override fun setup(lifecycle: Lifecycle) {
            events += "start second"
            lifecycle.onClose { events += "stop second" }
        }
    }

    private inner class Broken : IService {
        override fun setup(lifecycle: Lifecycle) {
            lifecycle.onClose { events += "stop broken" }
            throw IllegalArgumentException("can't start")
        }
    }

    @Test
    fun `cleanup runs once, newest first`() {
        val lifecycle = Lifecycle(plugin, "Test")
        lifecycle.onClose { events += "a" }
        lifecycle.onClose { events += "b" }
        lifecycle.close()
        lifecycle.close()
        assertEquals(listOf("b", "a"), events)
    }

    @Test
    fun `a failing cleanup doesn't stop the others`() {
        val lifecycle = Lifecycle(plugin, "Test")
        lifecycle.onClose { events += "a" }
        lifecycle.onClose { throw IllegalStateException("broken") }
        lifecycle.onClose { throw IOException("the disk is full") }
        lifecycle.onClose { events += "b" }
        lifecycle.close()
        assertEquals(listOf("b", "a"), events)
    }

    @Test
    fun `cleaning up a collection continues after one fails`() {
        val items = mutableListOf("a", "broken")
        val lifecycle = Lifecycle(plugin, "Test")
        lifecycle.onCloseForEach({ items }) {
            check(it != "broken")
            events += it
        }
        items += "added later"
        lifecycle.close()
        assertEquals(listOf("a", "added later"), events)
    }

    @Test
    fun `nothing can start after it closed`() {
        val lifecycle = Lifecycle(plugin, "Test")
        lifecycle.close()
        assertThrows<IllegalStateException> { lifecycle.onClose {} }
    }

    @Test
    fun `services stop in the opposite order, and can still be looked up`() {
        val first = First()
        val services = ServiceRegistry(plugin)
        services.add(first)
        services.add(Second())
        services.start()
        services.close()
        assertEquals(listOf("start first", "start second", "stop second", "stop first"), events)
        assertSame(first, services.get(First::class.java))
    }

    @Test
    fun `a service that fails to start is cleaned up, and later ones never start`() {
        val services = ServiceRegistry(plugin)
        services.add(First())
        services.add(Broken())
        services.add(Second())
        assertThrows<IllegalArgumentException> { services.start() }
        services.close()
        assertEquals(listOf("start first", "stop broken", "stop first"), events)
    }

    @Test
    fun `missing and duplicate services are reported`() {
        val services = ServiceRegistry(plugin)
        assertThrows<IllegalStateException> { services.get(First::class.java) }
        services.add(First())
        assertThrows<IllegalStateException> { services.add(First()) }
    }
}
