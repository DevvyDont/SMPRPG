package xyz.devvydont.smprpg.blockbreaking

import com.comphenix.protocol.ProtocolLibrary
import com.comphenix.protocol.ProtocolManager
import io.papermc.paper.event.player.PlayerArmSwingEvent
import org.bukkit.Bukkit
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.block.BlockDamageEvent
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.util.time.TickTime
import java.util.UUID

class PacketManager : Listener {
    val plugin: SMPRPG = SMPRPG.plugin

    val manager: ProtocolManager = ProtocolLibrary.getProtocolManager()

    val damage: BlockDamage

    init {
        Bukkit.getPluginManager().registerEvents(this, plugin)
        damage = BlockDamage()
        checkArmAnimation()
    }

    /**
     * Clients swing on every tick that they mine. This uses Paper's event instead of a ProtocolLib listener, because the
     * packet behind it was renamed in Minecraft 26.4 and ProtocolLib silently stopped delivering it.
     */
    @EventHandler(priority = EventPriority.MONITOR)
    @Suppress("unused")
    private fun onArmSwing(event: PlayerArmSwingEvent) {
        markSwinging(event.player)
    }

    private fun markSwinging(player: Player) {
        armSwinging[player.uniqueId] = System.currentTimeMillis()
    }

    @EventHandler(priority = EventPriority.LOWEST)
    private fun blockStartBreaking(event: BlockDamageEvent) {
        event.isCancelled = true // Cancel any vanilla behavior
        markSwinging(event.player) // The first swing can arrive a tick after mining starts
        BlockDamage.cancelTaskWithBlockReset(event.player)
        damage.configureBreakingPacket(event.player, event.block)
    }

    /**
     * Checks that an arm swing packet was delivered in the last tick (0.15 seconds)
     */
    private fun checkArmAnimation() {
        Bukkit.getScheduler().scheduleSyncRepeatingTask(plugin, {
            // Clone our keyset so that we can avoid concurrent modification.
            val keySet: MutableSet<UUID> = armSwinging.keys.toMutableSet()
            val currentTime = System.currentTimeMillis()
            for (uuid in keySet) {
                if (armSwinging.get(uuid)!! + 150 < currentTime) {
                    armSwinging.remove(uuid)
                }
            }
        }, TickTime.INSTANTANEOUSLY, TickTime.TICK)
    }

    companion object {
        @JvmField
		var armSwinging: HashMap<UUID, Long> = HashMap()
        val blockPropertiesRegistry = BlockPropertiesRegistry()  // Hacky, but this initializes the class for static references.
    }
}
