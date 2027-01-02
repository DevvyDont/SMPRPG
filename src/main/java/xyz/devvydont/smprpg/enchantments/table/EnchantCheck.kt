package xyz.devvydont.smprpg.enchantments.table

import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.enchantments.CustomEnchantment

/** Whether an item can be enchanted with a scroll, and if not, the first reason why. */
sealed interface EnchantCheck {
    data object MissingItem : EnchantCheck
    data object MissingScroll : EnchantCheck

    /** One For All can't share an item with any other enchantment. */
    data object OneForAllConflict : EnchantCheck
    data object Conflict : EnchantCheck
    data object WrongItem : EnchantCheck
    data object MaxLevel : EnchantCheck

    /** The enchantment has no recipe for this level yet. */
    data object MissingRecipe : EnchantCheck
    data class MagicLevelTooLow(val required: Int) : EnchantCheck
    data class ShelfPowerTooLow(val required: Int) : EnchantCheck
    data class MissingDivinity(val present: Int) : EnchantCheck
    data class MissingReagents(val reagents: List<ItemStack>) : EnchantCheck
    data class Ready(val enchantment: CustomEnchantment, val level: Int, val reagents: List<ItemStack>) : EnchantCheck
}
