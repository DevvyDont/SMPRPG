package xyz.devvydont.smprpg.damage

import org.bukkit.Difficulty
import org.bukkit.NamespacedKey
import org.bukkit.Sound
import org.bukkit.World
import org.bukkit.attribute.Attribute
import org.bukkit.entity.AbstractArrow
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.entity.Trident
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.entity.EntityShootBowEvent
import org.bukkit.event.entity.ProjectileLaunchEvent
import org.bukkit.persistence.PersistentDataType
import xyz.devvydont.smprpg.events.damage.DamageDealtEvent
import xyz.devvydont.smprpg.util.listeners.ToggleableListener

private val PROJECTILE_DAMAGE_KEY = NamespacedKey("smprpg", "projectile_damage")
private const val DEFAULT_PROJECTILE_DAMAGE = 5.0

/** The damage a projectile deals when it hits. Arrows deal less if they are slow. */
var Entity.projectileDamage: Double
    get() = persistentDataContainer.getOrDefault(PROJECTILE_DAMAGE_KEY, PersistentDataType.DOUBLE, DEFAULT_PROJECTILE_DAMAGE)
    set(damage) = persistentDataContainer.set(PROJECTILE_DAMAGE_KEY, PersistentDataType.DOUBLE, damage)

/** Gives projectiles the strength their shooter had when they shot them. */
class ProjectileDamageListener : ToggleableListener() {

    @EventHandler(priority = EventPriority.LOWEST)
    @Suppress("unused")
    private fun onShootBow(event: EntityShootBowEvent) {
        val shooter = event.entity
        val projectile = event.projectile
        if (projectile is AbstractArrow && (event.force >= CRITICAL_BOW_FORCE || CriticalHits.rollChance(shooter)))
            projectile.isCritical = true

        val strength = strengthOf(shooter)
            ?: return
        // Mobs never reach the arrow speed that deals full damage, so their arrows get a boost.
        val aim = if (shooter is Player) 1.0 else worldDifficultyMultiplier(shooter.world) * MOB_BOW_MULTIPLIER
        projectile.projectileDamage = strength * event.force * aim * misuseMultiplier(shooter, "shooting arrows")
    }

    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    @Suppress("unused")
    private fun onLaunchProjectile(event: ProjectileLaunchEvent) {
        val projectile = event.entity
        val shooter = projectile.shooter as? LivingEntity
            ?: return
        val strength = strengthOf(shooter)
            ?: return

        if (projectile is Trident) {
            if (shooter is Player)
                projectile.isCritical = true
            val aim = if (shooter is Player) 1.0 else worldDifficultyMultiplier(shooter.world)
            projectile.projectileDamage = strength * aim * misuseMultiplier(shooter, "throwing tridents")
        } else if (projectile !is AbstractArrow) { // Other arrows are handled when the bow is shot, which knows its force.
            projectile.projectileDamage = strength
        }
    }

    @EventHandler
    @Suppress("unused")
    private fun onArrowHit(event: DamageDealtEvent) {
        if (event.projectile !is AbstractArrow || event.dealer !is Player || event.damaged is Player)
            return
        event.dealer.playSound(event.dealer.location, Sound.ENTITY_ARROW_HIT_PLAYER, .75f, .8f)
    }

    private fun strengthOf(shooter: LivingEntity): Double? = shooter.getAttribute(Attribute.ATTACK_DAMAGE)?.value

    private fun misuseMultiplier(shooter: LivingEntity, action: String): Double {
        if (!WeaponMisuse.isMisusingHands(shooter))
            return 1.0
        WeaponMisuse.complain(shooter, "You seem to be struggling $action correctly with the items you are holding...")
        return WeaponMisuse.DAMAGE_MULTIPLIER
    }

    private fun worldDifficultyMultiplier(world: World): Double = when (world.difficulty) {
        Difficulty.PEACEFUL -> 0.25
        Difficulty.EASY -> 0.5
        Difficulty.NORMAL -> 0.75
        Difficulty.HARD -> 1.0
    }

    private companion object {
        const val CRITICAL_BOW_FORCE = 0.95f
        const val MOB_BOW_MULTIPLIER = 1.75
    }
}
