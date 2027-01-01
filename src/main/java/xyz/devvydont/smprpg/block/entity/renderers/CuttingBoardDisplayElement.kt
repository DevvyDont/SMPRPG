package xyz.devvydont.smprpg.block.entity.renderers

import it.unimi.dsi.fastutil.ints.IntList
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket
import net.minecraft.network.protocol.game.ClientboundRemoveEntitiesPacket
import net.minecraft.network.protocol.game.ClientboundSetEntityDataPacket
import net.minecraft.world.phys.Vec3
import org.bukkit.Bukkit
import org.bukkit.craftbukkit.entity.CraftEntityType
import net.momirealms.craftengine.core.block.entity.render.element.BlockEntityElement
import net.momirealms.craftengine.core.entity.player.Player
import net.momirealms.craftengine.core.world.BlockPos
import xyz.devvydont.smprpg.block.entity.CuttingBoardBlockEntityController
import java.util.*

/**
 * Renders the item sitting on a cutting board as a client-side (fake) item-display entity,
 * driven entirely through packets so no real server entity is ever spawned.
 *
 * Everything that depends on the block entity's world is allocated **lazily**, on the first
 * [show]/[update], rather than in the constructor: CraftEngine assigns the backing block
 * entity's world via `setWorld(...)` *after* this element is constructed, so touching
 * `boardEntity.blockEntity.world` during construction would risk a null world. By the time a
 * player is shown the element its chunk is loaded and the world is set.
 */
class CuttingBoardDisplayElement(val boardEntity: CuttingBoardBlockEntityController, val pos: BlockPos) : BlockEntityElement {

    @Suppress("DEPRECATION") // Bukkit.getUnsafe() is the only public accessor for a fresh entity id.
    private val entityId: Int by lazy {
        val bukkitWorld = boardEntity.blockEntity.world.world.platformWorld() as org.bukkit.World
        Bukkit.getUnsafe().nextEntityId(bukkitWorld)
    }

    private val cachedSpawnPacket: Any by lazy { buildSpawnPacket() }
    private val cachedDespawnPacket: Any by lazy { buildDespawnPacket() }

    private fun buildSpawnPacket(): Any {
        val spawnConstructor = ClientboundAddEntityPacket::class.java.getConstructor(
            Int::class.java,    // entityId
            UUID::class.java,   // uuid
            Double::class.java, // x
            Double::class.java, // y
            Double::class.java, // z
            Float::class.java,  // pitch
            Float::class.java,  // yaw
            net.minecraft.world.entity.EntityType::class.java,  // entityType
            Int::class.java,  // data
            net.minecraft.world.phys.Vec3::class.java,  // velocity
            Double::class.java,  // extraData
        )
        return spawnConstructor.newInstance(
            entityId,
            UUID.randomUUID(),
            pos.x.toDouble(),
            pos.y.toDouble(),
            pos.z.toDouble(),
            0.0f,
            0.0f,
            CraftEntityType.bukkitToMinecraft(org.bukkit.entity.EntityType.ITEM_DISPLAY),
            0,
            Vec3.ZERO,
            0.0
        )
    }

    private fun buildDespawnPacket(): Any {
        val despawnConstructor = ClientboundRemoveEntitiesPacket::class.java.getConstructor(
            IntList::class.java
        )
        return despawnConstructor.newInstance(IntList.of(entityId))
    }

    override fun show(player: Player) {
        player.sendPacket(cachedSpawnPacket, false)
        update(player)
    }

    override fun hide(player: Player) {
        player.sendPacket(cachedDespawnPacket, false)
    }

    override fun update(player: Player) {
        val metadata = boardEntity.cacheMetadata
        val setEntityDataConstructor = ClientboundSetEntityDataPacket::class.java.getConstructor(
            Int::class.java,
            List::class.java
        )
        val packet = setEntityDataConstructor.newInstance(entityId, metadata)
        player.sendPacket(packet, false)
    }
}
