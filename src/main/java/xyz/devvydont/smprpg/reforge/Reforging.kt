package xyz.devvydont.smprpg.reforge

import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.items.ItemRarity
import xyz.devvydont.smprpg.items.interfaces.IAttributeItem
import xyz.devvydont.smprpg.services.EconomyService
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.services.ItemService
import kotlin.random.Random

/** Pays for and rolls random reforges, as the reforge table does. */
object Reforging {
    private const val EXPERIENCE_DIVISOR = 10

    /** What rolling a new reforge costs, and which ones it can give. */
    class Offer(val cost: Long, val reforges: List<ReforgeBase>)

    /** @return null if the item can't get a reforge that it doesn't already have. */
    fun offerFor(item: ItemStack): Offer? {
        val blueprint = ItemService.blueprint(item)
        if (blueprint !is IAttributeItem)
            return null

        val current = blueprint.getReforgeType(item)
        val reforges = ReforgeType.entries
            .filter { it != current && it.isRollable && it.isAllowed(blueprint.itemClassification) }
            .mapNotNull { SMPRPG.getService(ItemService::class.java).getReforge(it) }
        if (reforges.isEmpty())
            return null

        return Offer(costFor(blueprint.getRarity(item)), reforges)
    }

    /**
     * Charges the player and gives the item a random new reforge.
     * @return false if the item can't be reforged or the player can't afford it, in which case nothing changes.
     */
    fun reforge(player: Player, item: ItemStack): Boolean {
        val offer = offerFor(item) ?: return false
        if (!SMPRPG.getService(EconomyService::class.java).spendMoney(player, offer.cost))
            return false

        offer.reforges.random(Random.Default).apply(item)
        awardExperience(player, item)
        return true
    }

    private fun costFor(rarity: ItemRarity): Long = when (rarity) {
        ItemRarity.COMMON -> 250
        ItemRarity.UNCOMMON -> 500
        ItemRarity.RARE -> 1_000
        ItemRarity.EPIC -> 2_500
        ItemRarity.LEGENDARY -> 5_000
        ItemRarity.MYTHIC -> 10_000
        ItemRarity.DIVINE -> 25_000
        else -> 50_000
    }

    private fun awardExperience(player: Player, item: ItemStack) {
        val blueprint = ItemService.blueprint(item)
        if (blueprint !is IAttributeItem)
            return

        val experience = (blueprint.getRarity(item).ordinal + 1) * blueprint.powerRating / EXPERIENCE_DIVISOR
        SMPRPG.getService(EntityService::class.java).getPlayerInstance(player).magicSkill.addExperience(experience)
    }
}
