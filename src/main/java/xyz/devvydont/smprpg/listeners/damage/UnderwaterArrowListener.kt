package xyz.devvydont.smprpg.listeners.damage

import org.bukkit.entity.Projectile
import org.bukkit.event.EventHandler
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.util.Vector
import xyz.devvydont.smprpg.items.interfaces.IUnderwaterBow
import xyz.devvydont.smprpg.lifecycle.Lifecycle
import xyz.devvydont.smprpg.lifecycle.LifecycleListener
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.time.TickTime

/**
 * Main purpose for this listener is to permit certain bows/projectiles to
 * move without impediment underwater. Neptune Shortbow will fire arrows
 * that won't be slowed down in water this way.
 */

class UnderwaterArrowListener : LifecycleListener {

    val trackedProjectiles : MutableMap<Projectile, Vector> = mutableMapOf()

    override fun onStart(lifecycle: Lifecycle) {
        lifecycle.every(TickTime.TICK) { moveArrows() }
    }

    /**
     * Takes control of arrow speed manually. We approximate values from NMS to get a best fit for how the arrow should
     * behave underwater.
     */
    private fun moveArrows() {
        // Clone our trackedProjectiles map to avoid concurrent modification exceptions
        val projectileIterMap = trackedProjectiles.toMutableMap()
        for (projectilePair in projectileIterMap) {
            val projectile = projectilePair.key
            if (projectile.isDead) {
                trackedProjectiles.remove(projectile)
                continue
            }

            if (projectile.isInWater) {
                val velocity: Vector = projectilePair.value.multiply(0.99f)
                if (projectile.hasGravity()) {
                    velocity.add(GRAVITY_VECTOR)
                }

                if (projectile.isOnGround) {
                    velocity.zero()
                    trackedProjectiles.remove(projectile)
                }

                projectilePair.setValue(velocity)
                projectile.velocity = velocity
            }
        }
    }

    @EventHandler
    fun onShootArrow(event : EntityShootBowEvent) {
        if (event.bow == null) return

        val bowBp = ItemService.blueprint(event.bow!!)
        if (bowBp is IUnderwaterBow)
            this.trackedProjectiles.put(event.projectile as Projectile, event.projectile.velocity)
    }

    companion object {
        val GRAVITY_VECTOR : Vector = Vector(0.0, -0.05, 0.0)
    }
}