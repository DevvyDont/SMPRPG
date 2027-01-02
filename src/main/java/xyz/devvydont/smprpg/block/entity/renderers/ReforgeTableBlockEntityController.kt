package xyz.devvydont.smprpg.block.entity.renderers

import com.destroystokyo.paper.ParticleBuilder
import kr.toxicity.model.api.animation.AnimationModifier
import kr.toxicity.model.api.tracker.DummyTracker
import kr.toxicity.model.api.tracker.ModelScaler
import net.momirealms.craftengine.core.block.ImmutableBlockState
import net.momirealms.craftengine.core.block.entity.BlockEntity
import net.momirealms.craftengine.core.block.entity.BlockEntityController
import net.momirealms.craftengine.core.block.entity.tick.BlockEntityTicker
import net.momirealms.craftengine.core.world.CEWorld
import org.bukkit.Bukkit
import org.bukkit.Location
import org.bukkit.Particle
import org.bukkit.Sound
import org.bukkit.World

class ReforgeTableBlockEntityController(blockEntity: BlockEntity): BlockEntityController(blockEntity) {

    enum class ReforgeTableAnimationState {
        IDLE,
        INTO_HAMMER,
        HAMMER,
        INTO_IDLE
    }

    private var tracker: DummyTracker? = null
    var currState = ReforgeTableAnimationState.IDLE
        private set
    private var clock = 0
    private var isPlayerNearby = false

    private val tableLocation: Location
        get() = Location(
            blockEntity.world.world.platformWorld() as World,
            blockEntity.pos.x.toDouble(),
            blockEntity.pos.y.toDouble(),
            blockEntity.pos.z.toDouble()
        )

    private fun enterIdle() {
        val tracker = findTracker() ?: return
        clock = 0
        currState = ReforgeTableAnimationState.INTO_IDLE
        tracker.animate("idle_into", AnimationModifier.DEFAULT_WITH_PLAY_ONCE) {
            tracker.location().task {
                tracker.animate("idle")
                clock = 0
                currState = ReforgeTableAnimationState.IDLE
            }
        }
    }

    private fun enterHammer() {
        val tracker = findTracker() ?: return
        clock = 0
        currState = ReforgeTableAnimationState.INTO_HAMMER
        tracker.animate("hammer_into", AnimationModifier.DEFAULT_WITH_PLAY_ONCE) {
            tracker.location().task {
                tracker.animate("hammer")
                clock = 0
                currState = ReforgeTableAnimationState.HAMMER
            }
        }
    }

    /** The model on the table, or null if CraftEngine hasn't created it yet. Assumes that it is the block's only renderer. */
    private fun findTracker(): DummyTracker? {
        tracker?.let { return it }

        val chunk = blockEntity.world.getChunkAtIfLoaded(blockEntity.pos)
        val element = chunk?.getConstantBlockEntityRenderer(blockEntity.pos)?.elements?.firstOrNull() ?: return null
        val trackerField = element::class.java.getDeclaredField("dummyTracker")
        trackerField.isAccessible = true
        val found = trackerField.get(element) as? DummyTracker ?: return null
        found.scaler(ModelScaler.value(MODEL_SCALE))
        tracker = found
        return found
    }

    override fun <C : BlockEntityController?> createBlockEntityTicker(level: CEWorld, state: ImmutableBlockState): BlockEntityTicker<C> =
        createTickerHelper<C, ReforgeTableBlockEntityController>(BlockEntityTicker { _, _, _, table -> table.tick() })

    /** Hammers while someone is nearby. */
    private fun tick() {
        if (Bukkit.getCurrentTick() % PLAYER_CHECK_INTERVAL == 0)
            isPlayerNearby = tableLocation.getNearbyPlayers(HAMMER_DISTANCE).isNotEmpty()

        if (isPlayerNearby && currState == ReforgeTableAnimationState.IDLE)
            enterHammer()
        else if (!isPlayerNearby && currState == ReforgeTableAnimationState.HAMMER)
            enterIdle()

        if (currState == ReforgeTableAnimationState.HAMMER && clock == HAMMER_HIT) {
            playHit()
            clock = HAMMER_HIT - HAMMER_CYCLE
        }
        clock++
    }

    private fun playHit() {
        val location = tableLocation
        location.world.playSound(location, Sound.BLOCK_ANVIL_PLACE, 0.5f, 2f)
        ParticleBuilder(Particle.CRIT)
            .location(location.add(0.5, 0.85, 0.5))
            .count(10)
            .speed(0.0)
            .offset(0.2, 0.0, 0.2)
            .spawn()
    }

    private companion object {
        const val PLAYER_CHECK_INTERVAL = 4
        const val HAMMER_DISTANCE = 2.5
        const val MODEL_SCALE = 1.015f
        /** When the hammer hits the table, and how long until it does so again, in ticks. */
        const val HAMMER_HIT = 15
        const val HAMMER_CYCLE = 40
    }
}
