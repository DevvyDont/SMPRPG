package xyz.devvydont.smprpg.trading

import org.bukkit.Bukkit
import org.bukkit.Material
import org.bukkit.NamespacedKey
import org.bukkit.entity.Villager
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.entity.VillagerAcquireTradeEvent
import org.bukkit.event.player.PlayerInteractEntityEvent
import org.bukkit.inventory.MerchantRecipe
import org.bukkit.persistence.PersistentDataType
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.util.listeners.ToggleableListener
import java.util.UUID

/**
 * Gives villagers the trades from [VillagerTradePools] instead of vanilla's.
 *
 * Vanilla fires one event per trade it picked, but our pools can hand out a different number of trades. So every vanilla
 * trade of a replaced pool is cancelled, and the first one triggers our own roll for the whole level.
 *
 * Vanilla fires nothing at all when its picks turn out invalid, such as gear that failed to enchant. Villagers remember
 * the last level we rolled for, so a missed level is caught up on when a player talks to them.
 */
class VillagerTradeListener : ToggleableListener() {

    private data class LevelUp(val villager: UUID, val level: Int, val tick: Int)

    private val rolledLevelKey = NamespacedKey(SMPRPG.plugin, "rolled_trade_level")
    private var lastRolled: LevelUp? = null

    @EventHandler(ignoreCancelled = true)
    @Suppress("unused")
    private fun onAcquireTrade(event: VillagerAcquireTradeEvent) {
        val villager = event.entity as? Villager ?: return
        if (villager.profession == Villager.Profession.LIBRARIAN) {
            event.recipe = adjustLibrarianBook(event.recipe, villager.villagerLevel)
            return
        }

        val pool = VillagerTradePools.find(villager.profession, villager.villagerLevel) ?: return
        event.isCancelled = true

        val levelUp = LevelUp(villager.uniqueId, villager.villagerLevel, Bukkit.getCurrentTick())
        if (levelUp == lastRolled)
            return

        lastRolled = levelUp
        roll(villager, villager.recipes, pool)
    }

    /**
     * Runs before the item service refreshes the items in the villager's trades for display.
     */
    @EventHandler(priority = EventPriority.LOWEST, ignoreCancelled = true)
    @Suppress("unused")
    private fun onTalkToVillager(event: PlayerInteractEntityEvent) {
        val villager = event.rightClicked as? Villager ?: return
        rollMissedLevel(villager)
    }

    private fun rollMissedLevel(villager: Villager) {
        val pool = VillagerTradePools.find(villager.profession, villager.villagerLevel) ?: return

        // Reading the trades makes vanilla generate them if it hasn't yet, which normally triggers our roll.
        val trades = villager.recipes
        val rolledLevel = villager.persistentDataContainer.get(rolledLevelKey, PersistentDataType.STRING)
        if (rolledLevel == describeLevel(villager))
            return

        // Villagers that got their trades before we tracked levels keep them, rather than being given a second batch.
        if (rolledLevel == null && trades.isNotEmpty()) {
            markRolled(villager)
            return
        }

        roll(villager, trades, pool)
    }

    private fun markRolled(villager: Villager) {
        villager.persistentDataContainer.set(rolledLevelKey, PersistentDataType.STRING, describeLevel(villager))
    }

    private fun roll(villager: Villager, trades: List<MerchantRecipe>, pool: VillagerTradePool) {
        markRolled(villager)
        villager.recipes = trades + pool.roll()
    }

    private fun describeLevel(villager: Villager): String {
        return "${villager.profession.key()}/${villager.villagerLevel}"
    }

    /**
     * Librarians keep vanilla's enchanted books, but each one costs more, sells once, and is worth more experience.
     */
    private fun adjustLibrarianBook(vanilla: MerchantRecipe, level: Int): MerchantRecipe {
        if (vanilla.result.type != Material.ENCHANTED_BOOK)
            return vanilla

        val adjusted = MerchantRecipe(vanilla)
        adjusted.maxUses = 1
        adjusted.villagerExperience = BOOK_EXPERIENCE[level - 1]
        adjusted.ingredients = vanilla.ingredients.map { ingredient ->
            if (ingredient.type == Material.EMERALD)
                ingredient.asQuantity((ingredient.amount + BOOK_SURCHARGE).coerceAtMost(ingredient.maxStackSize))
            else
                ingredient
        }
        return adjusted
    }

    private companion object {
        const val BOOK_SURCHARGE = 10

        /** Villager experience per book, indexed by villager level. Masters have no further level to gain. */
        val BOOK_EXPERIENCE = listOf(5, 25, 50, 75, 0)
    }
}
