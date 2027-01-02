package xyz.devvydont.smprpg.services

import net.kyori.adventure.text.format.NamedTextColor
import net.milkbowl.vault.economy.Economy
import org.bukkit.OfflinePlayer
import org.bukkit.entity.Player
import org.bukkit.plugin.ServicePriority
import xyz.devvydont.smprpg.SMPRPG.Companion.plugin
import xyz.devvydont.smprpg.economy.BalanceStore
import xyz.devvydont.smprpg.economy.VaultEconomyProvider
import xyz.devvydont.smprpg.lifecycle.Lifecycle
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.formatting.Symbols
import java.io.File
import java.sql.SQLException
import java.text.DecimalFormat
import java.util.UUID
import java.util.logging.Level
import kotlin.math.roundToLong

/**
 * Owns every player's coins. Balances are whole numbers, never negative, and saved as soon as they change.
 * Other plugins reach the same balances through Vault, see [VaultEconomyProvider].
 */
class EconomyService : IService {
    private lateinit var balances: BalanceStore

    override fun setup(lifecycle: Lifecycle) {
        plugin.dataFolder.mkdirs()
        balances = BalanceStore(File(plugin.dataFolder, DATABASE_FILE_NAME))
        lifecycle.onClose { balances.close() }
        plugin.server.servicesManager.register(Economy::class.java, VaultEconomyProvider(this), plugin, ServicePriority.Normal)
        lifecycle.onClose { plugin.server.servicesManager.unregister(Economy::class.java) }
    }

    /**
     * Give a player money. This is for generating money into the economy
     * Will always round to the nearest whole number
     * @param player The player to give money to, doesn't need to be online at the moment
     * @param amount The amount of coins to give a player
     * @return true if successful, false if the amount is invalid or would exceed the balance limit
     */
    @Synchronized
    fun addMoney(player: OfflinePlayer, amount: Double): Boolean {
        if (!isValidAmount(amount))
            return false

        return updateBalances(mapOf(player.uniqueId to getMoney(player) + toCoins(amount)))
    }

    /**
     * Take a player's money as a transaction to the server. This is used for various methods of fees and money
     * transfer across the server. Will always round to the nearest whole number
     * @param player The player to take money from, doesn't need to be online at the moment
     * @param amount The amount of coins to take from a player
     * @return true if successful, false if the amount is invalid or more than the player has
     */
    @Synchronized
    fun takeMoney(player: OfflinePlayer, amount: Double): Boolean {
        if (!isValidAmount(amount))
            return false

        return updateBalances(mapOf(player.uniqueId to getMoney(player) - toCoins(amount)))
    }

    /**
     * Move money between two players. Either both balances change, or neither does.
     * @return true if successful, false if the amount is invalid, unaffordable, or the recipient can't hold it
     */
    @Synchronized
    fun transferMoney(from: OfflinePlayer, to: OfflinePlayer, coins: Long): Boolean {
        if (from.uniqueId == to.uniqueId || coins !in 1..MAXIMUM_BALANCE)
            return false

        return updateBalances(mapOf(
            from.uniqueId to getMoney(from) - coins,
            to.uniqueId to getMoney(to) + coins
        ))
    }

    /**
     * A variation of EconomyService#takeMoney()
     * This version also calls takeMoney(), but also alerts the user in chat that their balance was updated.
     * As a consequence of this, an online player is required so that we can send them a message.
     *
     *
     * This method also assumes that the player already has enough money, and this method may behave unexpectedly if
     * the process of checking for sufficient funds is skipped.
     * @param player The player to take money from.
     * @param cost The amount of money to take from the player.
     */
    fun spendMoney(player: Player, cost: Long) {
        this.takeMoney(player, cost.toDouble())
        player.sendMessage(
            ComponentUtils.merge(
                ComponentUtils.create(formatMoney(cost), NamedTextColor.GOLD),
                ComponentUtils.create(" has been taken from your account. Your balance is now "),
                ComponentUtils.create(formatMoney(getMoney(player)), NamedTextColor.GOLD)
            )
        )
    }

    /**
     * Sets the player's balance.
     * Returns true if the operation was successful, false otherwise.
     */
    @Synchronized
    fun setMoney(player: OfflinePlayer, amount: Double): Boolean {
        if (!isValidAmount(amount))
            return false

        return updateBalances(mapOf(player.uniqueId to toCoins(amount)))
    }

    /**
     * See a player's balance, this is represented in "coins" and is always an integer. Safe to call from any thread.
     * @param player Player to query balance of
     * @return The player's balance, or the starting balance if they never earned or spent anything
     */
    fun getMoney(player: OfflinePlayer): Long {
        return balances[player.uniqueId] ?: STARTING_BALANCE
    }

    /**
     * Formats a string for display across the plugin, this method specifically some number
     * @param player The player you want to format money for.
     * @return A clean user readable formatted representation of the money amount.
     */
    fun formatMoney(player: OfflinePlayer): String {
        return formatMoney(getMoney(player))
    }

    private fun updateBalances(changes: Map<UUID, Long>): Boolean {
        if (changes.values.any { it !in 0..MAXIMUM_BALANCE })
            return false

        return try {
            balances.save(changes)
            true
        } catch (exception: SQLException) {
            plugin.logger.log(Level.SEVERE, "Failed to save balances, the transaction was cancelled", exception)
            false
        }
    }

    companion object {
        private const val DATABASE_FILE_NAME = "economy.db"

        /** What a player has before they earn or spend anything. */
        private const val STARTING_BALANCE = 1_000L
        private const val MAXIMUM_BALANCE = 999_999_999_999L

        /**
         * Rounds an amount to the whole coins that would actually change hands.
         */
        fun toCoins(amount: Double): Long {
            return amount.roundToLong()
        }

        private fun isValidAmount(amount: Double): Boolean {
            return amount in 0.0..MAXIMUM_BALANCE.toDouble()
        }

        /**
         * Formats a string for display across the plugin, this method specifically some number
         * @param amount The amount you want to format.
         * @return A clean user readable formatted representation of the money amount.
         */
        @JvmStatic
        fun formatMoney(amount: Int): String {
            val number = DecimalFormat("#,###,###,###,###").format(amount.toLong())
            return String.format("%s%s", number, Symbols.COIN)
        }

        /**
         * Formats a string for display across the plugin, this method specifically some number
         * @param amount The amount you want to format.
         * @return A clean user readable formatted representation of the money amount.
         */
        @JvmStatic
        fun formatMoney(amount: Long): String {
            val number = DecimalFormat("###,###,###,###,###,###,###").format(amount)
            return String.format("%s%s", number, Symbols.COIN)
        }

        /**
         * Formats a string for display across the plugin, this method specifically some number
         * @param amount The amount you want to format.
         * @return A clean user readable formatted representation of the money amount.
         */
        @JvmStatic
        fun formatMoney(amount: Double): String {
            val number = DecimalFormat("###,###,###,###,###,###,###").format(amount)
            return String.format("%s%s", number, Symbols.COIN)
        }
    }
}
