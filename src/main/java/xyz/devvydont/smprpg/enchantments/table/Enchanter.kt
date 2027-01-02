package xyz.devvydont.smprpg.enchantments.table

import io.papermc.paper.datacomponent.DataComponentTypes
import org.bukkit.NamespacedKey
import org.bukkit.Sound
import org.bukkit.attribute.AttributeModifier
import org.bukkit.block.Block
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.enchantments.CustomEnchantment
import xyz.devvydont.smprpg.enchantments.recipe.EnchantmentRecipe
import xyz.devvydont.smprpg.events.CustomEnchantItemEvent
import xyz.devvydont.smprpg.services.AttributeService
import xyz.devvydont.smprpg.services.EnchantmentService
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.extensions.addEnchantment
import xyz.devvydont.smprpg.util.extensions.takeIfPresent
import kotlin.random.Random

/** Enchants items for a player at one enchanting table, following its requirements and rune bonuses. */
class Enchanter(
    private val player: Player,
    private val table: Block,
    private val surroundings: TableSurroundings,
    private val random: Random = Random.Default,
) {
    private val bonuses get() = surroundings.bonuses

    private val magicLevel get() = SMPRPG.getService(EntityService::class.java).getPlayerInstance(player).magicSkill.level

    fun check(item: ItemStack?, scroll: ItemStack?): EnchantCheck {
        if (item == null || item.isEmpty)
            return EnchantCheck.MissingItem
        val enchantment = enchantmentOn(scroll) ?: return EnchantCheck.MissingScroll

        return findConflict(item, enchantment) ?: checkRecipe(item, enchantment)
    }

    /**
     * Takes the reagents and the scroll, and changes the item. Both stacks must be the real ones, not copies.
     * @return false if [check] doesn't allow it, in which case nothing changes.
     */
    fun enchant(item: ItemStack?, scroll: ItemStack?): Boolean {
        val ready = check(item, scroll) as? EnchantCheck.Ready ?: return false
        if (item == null || scroll == null || !player.inventory.takeIfPresent(*ready.reagents.toTypedArray()))
            return false

        withMagicProficiency { addLevels(item, ready) }
        useScroll(scroll)
        ItemService.blueprint(item).updateItemData(item)
        player.playSound(player.location, Sound.BLOCK_ENCHANTMENT_TABLE_USE, 1f, 1f)
        return true
    }

    private fun enchantmentOn(scroll: ItemStack?): CustomEnchantment? {
        val stored = scroll?.getData(DataComponentTypes.STORED_ENCHANTMENTS)?.enchantments()?.keys?.firstOrNull() ?: return null
        return SMPRPG.getService(EnchantmentService::class.java).getEnchantment(stored)
    }

    private fun findConflict(item: ItemStack, enchantment: CustomEnchantment): EnchantCheck? {
        val others = item.enchantments.keys.filter { it.key != enchantment.key }
        val oneForAll = EnchantmentService.ONE_FOR_ALL.key
        return when {
            others.any { enchantment.key == oneForAll || it.key == oneForAll } -> EnchantCheck.OneForAllConflict
            others.any { it.conflictsWith(enchantment.enchantment) } -> EnchantCheck.Conflict
            enchantment.itemTypeTag !in ItemService.blueprint(item).itemClassification.itemTagKeys -> EnchantCheck.WrongItem
            else -> null
        }
    }

    private fun checkRecipe(item: ItemStack, enchantment: CustomEnchantment): EnchantCheck {
        val level = item.getEnchantmentLevel(enchantment.enchantment) + 1
        if (level > enchantment.maxLevel)
            return EnchantCheck.MaxLevel
        val recipe = enchantment.getRecipe(level) ?: return EnchantCheck.MissingRecipe

        val requiredLevel = bonuses.requiredLevel(recipe.power)
        val reagents = reagentsFor(recipe)
        return when {
            requiredLevel > magicLevel -> EnchantCheck.MagicLevelTooLow(requiredLevel)
            requiredLevel > surroundings.shelfPower -> EnchantCheck.ShelfPowerTooLow(requiredLevel)
            enchantment.isBlessing && !bonuses.allowsBlessings -> EnchantCheck.MissingDivinity(bonuses.divinity)
            !reagents.all(::playerHas) -> EnchantCheck.MissingReagents(reagents)
            else -> EnchantCheck.Ready(enchantment, level, reagents)
        }
    }

    private fun reagentsFor(recipe: EnchantmentRecipe): List<ItemStack> =
        recipe.ingredients.map { it.asQuantity(bonuses.reagentAmount(it.amount)) }

    /** Recipe ingredients have a raised stack size for display, so this compares with a newly made item. */
    private fun playerHas(reagent: ItemStack): Boolean {
        val blueprint = ItemService.blueprint(reagent)
        val plain = blueprint.generate().also(blueprint::updateItemData)
        return player.inventory.containsAtLeast(plain, reagent.amount)
    }

    private fun addLevels(item: ItemStack, ready: EnchantCheck.Ready) {
        addLevel(item, ready.enchantment, ready.level)
        if (!bonuses.rollExtraLevel(random) || !canReach(ready.enchantment, ready.level + 1))
            return

        addLevel(item, ready.enchantment, ready.level + 1)
        player.playSound(player.location, Sound.BLOCK_BEACON_ACTIVATE, 1f, 2f)
        player.playSound(player.location, Sound.BLOCK_BEACON_POWER_SELECT, 1f, 2f)
    }

    private fun addLevel(item: ItemStack, enchantment: CustomEnchantment, level: Int) {
        item.addEnchantment(enchantment, level)
        CustomEnchantItemEvent(player, table, item, enchantment.enchantment, level).callEvent()
    }

    private fun canReach(enchantment: CustomEnchantment, level: Int): Boolean {
        if (level > enchantment.maxLevel)
            return false
        val recipe = enchantment.getRecipe(level) ?: return false
        return bonuses.requiredLevel(recipe.power) <= magicLevel
    }

    private fun useScroll(scroll: ItemStack) {
        if (!bonuses.rollKeepScroll(random)) {
            scroll.amount--
            return
        }

        player.playSound(player.location, Sound.ENTITY_MOOSHROOM_CONVERT, 1f, 2f)
        player.playSound(player.location, Sound.ITEM_BOOK_PAGE_TURN, 1f, 1.25f)
    }

    /** Runes of Potential and Insight raise the magic experience from this enchantment only. */
    private fun withMagicProficiency(action: () -> Unit) {
        val proficiency = AttributeService.instance.getOrCreateAttribute(player, AttributeWrapper.MAGIC_PROFICIENCY)
        val bonus = bonuses.magicProficiency.toDouble()
        proficiency.addModifier(AttributeModifier(PROFICIENCY_KEY, bonus, AttributeModifier.Operation.ADD_NUMBER))
        try {
            action()
        } finally {
            proficiency.removeModifier(PROFICIENCY_KEY)
        }
    }

    private companion object {
        val PROFICIENCY_KEY = NamespacedKey(SMPRPG.plugin, "rune_magic_proficiency_bonus")
    }
}
