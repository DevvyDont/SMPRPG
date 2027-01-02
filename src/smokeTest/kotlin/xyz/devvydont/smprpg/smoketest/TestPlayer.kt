package xyz.devvydont.smprpg.smoketest

import com.mojang.authlib.GameProfile
import io.netty.channel.embedded.EmbeddedChannel
import it.unimi.dsi.fastutil.ints.Int2ObjectOpenHashMap
import net.minecraft.network.Connection
import net.minecraft.network.HashedStack
import net.minecraft.network.protocol.PacketFlow
import net.minecraft.network.protocol.game.ServerboundContainerClickPacket
import net.minecraft.network.protocol.game.ServerboundPlayerLoadedPacket
import net.minecraft.server.level.ClientInformation
import net.minecraft.server.level.ServerPlayer
import net.minecraft.server.network.CommonListenerCookie
import net.minecraft.server.players.NameAndId
import net.minecraft.util.ProblemReporter
import net.minecraft.world.inventory.ContainerInput
import net.minecraft.world.level.storage.TagValueInput
import org.bukkit.Bukkit
import org.bukkit.craftbukkit.CraftServer
import org.bukkit.craftbukkit.entity.CraftPlayer
import org.bukkit.entity.Player
import org.bukkit.inventory.Inventory
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.entity.player.ProfileDifficulty
import xyz.devvydont.smprpg.services.DifficultyService
import java.net.InetSocketAddress
import java.util.UUID

/**
 * A player without a client. Clicks go through the same packet handler as a real player's, so the server applies its own
 * rules and fires the same events.
 */
class TestPlayer private constructor(private val player: CraftPlayer) {

    /** Respawning replaces this. */
    private val handle: ServerPlayer get() = player.handle
    val bukkit: Player get() = player
    val cursor: ItemStack get() = bukkit.itemOnCursor
    val menu: Inventory get() = bukkit.openInventory.topInventory

    fun leftClick(slot: Int) = click(slot, LEFT_BUTTON, ContainerInput.PICKUP)
    fun shiftClick(slot: Int) = click(slot, LEFT_BUTTON, ContainerInput.QUICK_MOVE)
    fun doubleClick(slot: Int) = click(slot, LEFT_BUTTON, ContainerInput.PICKUP_ALL)
    fun dropFrom(slot: Int) = click(slot, WHOLE_STACK_BUTTON, ContainerInput.THROW)
    fun offhandSwap(slot: Int) = click(slot, OFFHAND_BUTTON, ContainerInput.SWAP)
    fun hotbarSwap(slot: Int, hotbarSlot: Int) = click(slot, hotbarSlot, ContainerInput.SWAP)

    /** Spreads the cursor over the slots, like holding the left button while moving over them. */
    fun drag(vararg slots: Int) {
        click(OUTSIDE, DRAG_START, ContainerInput.QUICK_CRAFT)
        for (slot in slots)
            click(slot, DRAG_ADD, ContainerInput.QUICK_CRAFT)
        click(OUTSIDE, DRAG_END, ContainerInput.QUICK_CRAFT)
    }

    /** The slot number that a click on the player's own inventory uses while a menu is open. */
    fun ownSlot(inventorySlot: Int): Int {
        val rows = if (inventorySlot < HOTBAR_SIZE) inventorySlot + MAIN_SIZE else inventorySlot - HOTBAR_SIZE
        return menu.size + rows
    }

    /** How many of an item the player has in their inventory and on the cursor. */
    fun count(item: ItemStack): Int =
        (bukkit.inventory.contents.filterNotNull() + cursor).filter { it.isSimilar(item) }.sumOf { it.amount }

    /** Empties the inventory and cursor, and closes any open menu. */
    fun reset() {
        bukkit.closeInventory()
        bukkit.setItemOnCursor(null)
        bukkit.inventory.clear()
    }

    /** The server protects players from damage until their client reports that it has loaded the world. */
    fun finishLoading() = handle.connection.handleAcceptPlayerLoad(ServerboundPlayerLoadedPacket())

    /** Runs what the server does for a player each tick, such as noticing new gear. It normally waits for their connection. */
    fun tick() = handle.doTick()

    fun respawn() = bukkit.spigot().respawn()

    /** Leaves the server, which saves the player. */
    fun quit() {
        playerList.remove(handle)
    }

    private fun click(slot: Int, button: Int, input: ContainerInput) {
        val container = handle.containerMenu
        handle.connection.handleContainerClick(
            ServerboundContainerClickPacket(
                container.containerId, container.stateId, slot.toShort(), button.toByte(), input,
                Int2ObjectOpenHashMap(), HashedStack.EMPTY
            )
        )
    }

    companion object {
        private const val LEFT_BUTTON = 0
        private const val OFFHAND_BUTTON = 40
        private const val WHOLE_STACK_BUTTON = 1
        private const val OUTSIDE = -999
        private const val DRAG_START = 0
        private const val DRAG_ADD = 1
        private const val DRAG_END = 2
        private const val HOTBAR_SIZE = 9
        private const val MAIN_SIZE = 27

        private val player by lazy { join("SmokeTester") }

        /** The one player shared by all tests, with nothing in their inventory. */
        fun fresh(): TestPlayer = player.also { it.reset() }

        private val server get() = (Bukkit.getServer() as CraftServer).server
        private val playerList get() = server.playerList

        /** Joins with the data that was saved when a player with this name last left. */
        fun join(name: String): TestPlayer {
            val profile = GameProfile(UUID.nameUUIDFromBytes("OfflinePlayer:$name".toByteArray()), name)
            val handle = ServerPlayer(server, server.overworld(), profile, ClientInformation.createDefault())
            val connection = Connection(PacketFlow.SERVERBOUND)
            EmbeddedChannel(connection)
            connection.address = InetSocketAddress("127.0.0.1", 1)
            playerList.loadPlayerData(NameAndId(profile)).ifPresent {
                handle.load(TagValueInput.create(ProblemReporter.DISCARDING, server.registryAccess(), it))
            }
            skipDifficultyMenu(handle.bukkitEntity)
            playerList.placeNewPlayer(connection, handle, CommonListenerCookie.createInitial(profile, false))
            return TestPlayer(handle.bukkitEntity)
        }

        /**
         * New players must pick a difficulty from a menu that reopens until they do, which would block every other menu.
         * Only the saved choice matters here. Applying it fails because the player hasn't joined yet.
         */
        private fun skipDifficultyMenu(player: CraftPlayer) {
            val difficultyService = SMPRPG.getService(DifficultyService::class.java)
            if (difficultyService.getDifficulty(player) != ProfileDifficulty.NOT_CHOSEN)
                return

            try {
                difficultyService.setDifficulty(player, ProfileDifficulty.STANDARD)
            } catch (_: RuntimeException) {
                SMPRPG.plugin.logger.info("Saved the test player's difficulty before they joined.")
            }
        }
    }
}
