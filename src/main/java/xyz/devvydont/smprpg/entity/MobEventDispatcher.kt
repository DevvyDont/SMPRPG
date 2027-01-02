package xyz.devvydont.smprpg.entity

import org.bukkit.event.Cancellable
import org.bukkit.event.Event
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.plugin.EventExecutor
import org.bukkit.plugin.Plugin
import java.lang.reflect.Method
import java.util.concurrent.CopyOnWriteArrayList
import java.util.logging.Level

/**
 * Passes events to the mobs that handle them.
 *
 * Mobs use [EventHandler] like any other [Listener], but there can be hundreds of them, and registering each one makes
 * Bukkit rebuild its handlers on every spawn and despawn. This registers with Bukkit once per kind of event and priority,
 * and keeps track of the mobs itself.
 *
 * A mob gets every event of that kind, not only its own, because some care about others. Bosses follow nearby players, for
 * example. Handlers have to check who the event is about.
 */
class MobEventDispatcher(private val plugin: Plugin) : Listener {

    private val handlersByClass = HashMap<Class<*>, List<Handler>>()
    private val routes = HashMap<RouteKey, Route>()

    /** Starts passing events to a mob. */
    fun add(mob: Listener) {
        for (handler in handlersOf(mob))
            handler.route.subscriptions.add(Subscription(mob, handler))
    }

    /** Stops passing events to a mob. */
    fun remove(mob: Listener) {
        for (handler in handlersOf(mob))
            handler.route.subscriptions.removeIf { it.mob === mob }
    }

    private fun handlersOf(mob: Listener) = handlersByClass.getOrPut(mob.javaClass) { findHandlers(mob.javaClass) }

    /** Follows Bukkit's rules: public methods count even if they are inherited, and others only on the class itself. */
    private fun findHandlers(mobClass: Class<*>): List<Handler> =
        (mobClass.methods + mobClass.declaredMethods).distinct()
            .filter { !it.isBridge && !it.isSynthetic && it.isAnnotationPresent(EventHandler::class.java) }
            .map(::createHandler)

    private fun createHandler(method: Method): Handler {
        val annotation = method.getAnnotation(EventHandler::class.java)
        val event = method.parameterTypes.single().asSubclass(Event::class.java)
        val route = routes.getOrPut(RouteKey(event, annotation.priority)) { createRoute(event, annotation.priority) }
        return Handler(route, EventExecutor.create(method, event), annotation.ignoreCancelled)
    }

    private fun createRoute(event: Class<out Event>, priority: EventPriority): Route {
        val route = Route(event)
        plugin.server.pluginManager.registerEvent(event, this, priority, { _, fired -> dispatch(route, fired) }, plugin)
        return route
    }

    private fun dispatch(route: Route, event: Event) {
        // Related events share their handlers, so this also gets the ones that a route isn't for.
        if (!route.event.isInstance(event))
            return

        for (subscription in route.subscriptions)
            dispatch(subscription, event)
    }

    private fun dispatch(subscription: Subscription, event: Event) {
        val (mob, handler) = subscription
        if (handler.ignoreCancelled && event is Cancellable && event.isCancelled)
            return

        try {
            handler.executor.execute(mob, event)
        } catch (failure: Throwable) { // Like Bukkit, so one broken mob can't keep events from the others.
            plugin.logger.log(Level.SEVERE, "${mob.javaClass.name} could not handle ${event.eventName}", failure)
        }
    }

    private data class RouteKey(val event: Class<out Event>, val priority: EventPriority)

    /** Handlers can spawn and remove mobs, which must not disturb an event that is still being passed on. */
    private class Route(val event: Class<out Event>) {
        val subscriptions = CopyOnWriteArrayList<Subscription>()
    }

    private class Handler(val route: Route, val executor: EventExecutor, val ignoreCancelled: Boolean)

    private data class Subscription(val mob: Listener, val handler: Handler)
}
