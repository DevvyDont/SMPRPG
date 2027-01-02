package xyz.devvydont.smprpg.services

import io.papermc.paper.chat.ChatRenderer
import io.papermc.paper.event.player.AsyncChatEvent
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import net.milkbowl.vault.chat.Chat
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.SMPRPG.Companion.plugin
import xyz.devvydont.smprpg.util.chat.CustomChatRenderer
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.formatting.PlayerChatInformation

class ChatService : IService, Listener {
    /** Supplies prefixes and suffixes. Missing when no permissions plugin provides them to Vault. */
    private var chat: Chat? = null

    override fun setup() {
        chat = plugin.server.servicesManager.getRegistration(Chat::class.java)?.provider
        if (chat == null)
            plugin.logger.info("No chat plugin found, so players will not have a prefix or suffix. Install LuckPerms to add them.")
    }

    override fun cleanup() {
        plugin.logger.info("Cleaning up ChatService")
    }

    private fun determineNameColor(player: OfflinePlayer): TextColor? {
        val difficulty = SMPRPG.getService(DifficultyService::class.java).getDifficulty(player)
        return difficulty.Color
    }

    fun getPlayerDisplay(player: OfflinePlayer): Component {
        val info = getPlayerInfo(player)
        return ComponentUtils.merge(
            Component.text(info.prefix, NamedTextColor.WHITE),
            ComponentUtils.create(player.name, info.nameColor)
        )
    }

    fun getPlayerInfo(player: Player): PlayerChatInformation {
        return PlayerChatInformation(
            player,
            chat?.getPlayerPrefix(player).orEmpty(),
            chat?.getPlayerSuffix(player).orEmpty(),
            determineNameColor(player)
        )
    }

    fun getPlayerInfo(player: OfflinePlayer): PlayerChatInformation {
        val world = Bukkit.getWorlds()[0].name
        return PlayerChatInformation(
            player,
            chat?.getPlayerPrefix(world, player).orEmpty(),
            chat?.getPlayerSuffix(world, player).orEmpty(),
            determineNameColor(player)
        )
    }

    /**
     * Injects the player level into a chat message no matter what chat plugins are doing.
     */
    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    @Suppress("unused")
    private fun onChat(event: AsyncChatEvent) {
        event.renderer(CHAT_RENDERER)
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    @Suppress("unused")
    private fun onJoin(event: PlayerJoinEvent) {
        val name = getPlayerDisplay(event.getPlayer())
        val msg = ComponentUtils.merge(
            name,
            ComponentUtils.create(" has joined the game!", NamedTextColor.YELLOW)
        )
        event.joinMessage(ComponentUtils.alert(msg, NamedTextColor.GREEN))
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    @Suppress("unused")
    private fun onLeave(event: PlayerQuitEvent) {
        val name = getPlayerDisplay(event.getPlayer())
        val msg = ComponentUtils.merge(
            name,
            ComponentUtils.create(" has left the game!", NamedTextColor.YELLOW)
        )
        event.quitMessage(ComponentUtils.alert(msg, NamedTextColor.RED))
    }

    companion object {
        /**
         * The chat formatter. Defines logic for how to display chat messages.
         */
        val CHAT_RENDERER: ChatRenderer = CustomChatRenderer()
    }
}
