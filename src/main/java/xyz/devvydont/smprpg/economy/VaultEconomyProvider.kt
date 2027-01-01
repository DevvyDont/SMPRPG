package xyz.devvydont.smprpg.economy

import net.milkbowl.vault.economy.AbstractEconomy
import net.milkbowl.vault.economy.EconomyResponse
import net.milkbowl.vault.economy.EconomyResponse.ResponseType
import org.bukkit.Bukkit
import org.bukkit.OfflinePlayer
import xyz.devvydont.smprpg.services.EconomyService

/**
 * Exposes [EconomyService] through Vault, so third party plugins share the same balances.
 *
 * Coins are whole numbers, so fractional amounts are rounded. Balances are global rather than per world, and banks are
 * not supported. Vault's name based methods only find players the server already knows, to avoid blocking web lookups.
 */
@Suppress("OVERRIDE_DEPRECATION")
class VaultEconomyProvider(private val economy: EconomyService) : AbstractEconomy() {

    override fun isEnabled(): Boolean = true
    override fun getName(): String = "SMPRPG"
    override fun fractionalDigits(): Int = 0
    override fun format(amount: Double): String = EconomyService.formatMoney(amount)
    override fun currencyNamePlural(): String = "coins"
    override fun currencyNameSingular(): String = "coin"

    override fun hasAccount(player: OfflinePlayer): Boolean = true
    override fun hasAccount(player: OfflinePlayer, worldName: String?): Boolean = true
    override fun hasAccount(playerName: String): Boolean = find(playerName) != null
    override fun hasAccount(playerName: String, worldName: String?): Boolean = hasAccount(playerName)
    override fun createPlayerAccount(player: OfflinePlayer): Boolean = true
    override fun createPlayerAccount(player: OfflinePlayer, worldName: String?): Boolean = true
    override fun createPlayerAccount(playerName: String): Boolean = hasAccount(playerName)
    override fun createPlayerAccount(playerName: String, worldName: String?): Boolean = hasAccount(playerName)

    override fun getBalance(player: OfflinePlayer): Double = economy.getMoney(player).toDouble()
    override fun getBalance(player: OfflinePlayer, world: String?): Double = getBalance(player)
    override fun getBalance(playerName: String): Double = find(playerName)?.let(::getBalance) ?: 0.0
    override fun getBalance(playerName: String, world: String?): Double = getBalance(playerName)

    override fun has(player: OfflinePlayer, amount: Double): Boolean = getBalance(player) >= amount
    override fun has(player: OfflinePlayer, worldName: String?, amount: Double): Boolean = has(player, amount)
    override fun has(playerName: String, amount: Double): Boolean = getBalance(playerName) >= amount
    override fun has(playerName: String, worldName: String?, amount: Double): Boolean = has(playerName, amount)

    override fun depositPlayer(player: OfflinePlayer, amount: Double): EconomyResponse {
        return respond(player, amount, economy.addMoney(player, amount))
    }

    override fun depositPlayer(player: OfflinePlayer, worldName: String?, amount: Double): EconomyResponse {
        return depositPlayer(player, amount)
    }

    override fun depositPlayer(playerName: String, amount: Double): EconomyResponse {
        return find(playerName)?.let { depositPlayer(it, amount) } ?: unknownPlayer(playerName)
    }

    override fun depositPlayer(playerName: String, worldName: String?, amount: Double): EconomyResponse {
        return depositPlayer(playerName, amount)
    }

    override fun withdrawPlayer(player: OfflinePlayer, amount: Double): EconomyResponse {
        return respond(player, amount, economy.takeMoney(player, amount))
    }

    override fun withdrawPlayer(player: OfflinePlayer, worldName: String?, amount: Double): EconomyResponse {
        return withdrawPlayer(player, amount)
    }

    override fun withdrawPlayer(playerName: String, amount: Double): EconomyResponse {
        return find(playerName)?.let { withdrawPlayer(it, amount) } ?: unknownPlayer(playerName)
    }

    override fun withdrawPlayer(playerName: String, worldName: String?, amount: Double): EconomyResponse {
        return withdrawPlayer(playerName, amount)
    }

    override fun hasBankSupport(): Boolean = false
    override fun getBanks(): List<String> = emptyList()
    override fun createBank(name: String?, player: String?): EconomyResponse = banksUnsupported()
    override fun deleteBank(name: String?): EconomyResponse = banksUnsupported()
    override fun bankBalance(name: String?): EconomyResponse = banksUnsupported()
    override fun bankHas(name: String?, amount: Double): EconomyResponse = banksUnsupported()
    override fun bankWithdraw(name: String?, amount: Double): EconomyResponse = banksUnsupported()
    override fun bankDeposit(name: String?, amount: Double): EconomyResponse = banksUnsupported()
    override fun isBankOwner(name: String?, playerName: String?): EconomyResponse = banksUnsupported()
    override fun isBankMember(name: String?, playerName: String?): EconomyResponse = banksUnsupported()

    private fun find(playerName: String): OfflinePlayer? = Bukkit.getOfflinePlayerIfCached(playerName)

    private fun respond(player: OfflinePlayer, amount: Double, success: Boolean): EconomyResponse {
        if (!success)
            return failure(ResponseType.FAILURE, getBalance(player), "Transaction rejected")
        return EconomyResponse(EconomyService.toCoins(amount).toDouble(), getBalance(player), ResponseType.SUCCESS, null)
    }

    private fun unknownPlayer(playerName: String): EconomyResponse {
        return failure(ResponseType.FAILURE, 0.0, "Unknown player $playerName")
    }

    private fun banksUnsupported(): EconomyResponse {
        return failure(ResponseType.NOT_IMPLEMENTED, 0.0, "Banks are not supported")
    }

    private fun failure(type: ResponseType, balance: Double, reason: String): EconomyResponse {
        return EconomyResponse(0.0, balance, type, reason)
    }
}
