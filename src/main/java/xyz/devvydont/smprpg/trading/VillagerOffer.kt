package xyz.devvydont.smprpg.trading

import io.papermc.paper.registry.RegistryAccess
import io.papermc.paper.registry.RegistryKey
import io.papermc.paper.registry.keys.tags.EnchantmentTagKeys
import io.papermc.paper.registry.tag.TagKey
import org.bukkit.Material
import org.bukkit.enchantments.Enchantment
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.MerchantRecipe
import org.bukkit.inventory.meta.EnchantmentStorageMeta
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.services.ItemService
import java.util.concurrent.ThreadLocalRandom

/**
 * How strongly reputation and demand move the price of an offer. The values are vanilla's.
 */
enum class PriceSensitivity(val multiplier: Float) {
    LOW(0.05f),
    HIGH(0.2f)
}

/**
 * Something a villager hands over.
 *
 * @property surcharge Extra cost on top of the offer's base price, used to charge more for better enchantments.
 */
class Goods(val item: ItemStack, val surcharge: Int = 0)

/**
 * A trade that a villager can roll. The traded items are created once per roll, so enchantments differ per villager.
 */
class VillagerOffer(
    private val cost: () -> ItemStack,
    private val goods: () -> Goods,
    private val maxUses: Int,
    private val villagerExperience: Int,
    private val priceSensitivity: PriceSensitivity
) {

    fun toRecipe(): MerchantRecipe {
        val price = cost()
        val sold = goods()
        price.amount = (price.amount + sold.surcharge).coerceAtMost(price.maxStackSize)

        val recipe = MerchantRecipe(sold.item, 0, maxUses, true, villagerExperience, priceSensitivity.multiplier)
        recipe.addIngredient(price)
        return recipe
    }

    companion object {
        private const val MIN_ENCHANTING_LEVELS = 5
        private const val MAX_ENCHANTING_LEVELS = 19
        private const val MAX_ENCHANTING_ATTEMPTS = 50

        fun plain(material: Material, amount: Int = 1): () -> ItemStack {
            return { ItemStack.of(material, amount) }
        }

        fun custom(type: CustomItemType, amount: Int = 1): () -> ItemStack {
            return { ItemService.generate(type, amount) }
        }

        fun unenchanted(item: () -> ItemStack): () -> Goods {
            return { Goods(item()) }
        }

        /**
         * Enchants gear the way vanilla villagers do: random enchanting levels, which are also added to the price.
         * Rolls often produce no enchantment at all (most of them, for leggings), so this retries, and never charges extra for plain gear.
         */
        fun enchanted(item: () -> ItemStack): () -> Goods {
            return {
                generateSequence { tryEnchant(item()) }
                    .take(MAX_ENCHANTING_ATTEMPTS)
                    .firstOrNull { it.item.enchantments.isNotEmpty() }
                    ?: Goods(item())
            }
        }

        /**
         * Creates a book with one random enchantment from a tag. The surcharge follows vanilla's librarian formula.
         */
        fun enchantedBook(options: TagKey<Enchantment>): () -> Goods {
            return {
                val random = ThreadLocalRandom.current()
                val enchantment = enchantments().getOrThrow(enchantments().getTag(options).values().random())
                val level = random.nextInt(enchantment.startLevel, enchantment.maxLevel + 1)
                val book = ItemStack.of(Material.ENCHANTED_BOOK)
                book.editMeta(EnchantmentStorageMeta::class.java) { it.addStoredEnchant(enchantment, level, true) }
                Goods(refresh(book), 2 + random.nextInt(5 + level * 10) + 3 * level)
            }
        }

        private fun tryEnchant(item: ItemStack): Goods {
            val random = ThreadLocalRandom.current()
            val levels = random.nextInt(MIN_ENCHANTING_LEVELS, MAX_ENCHANTING_LEVELS + 1)
            val options = enchantments().getTag(EnchantmentTagKeys.ON_TRADED_EQUIPMENT)
            return Goods(refresh(item.enchantWithLevels(levels, options, random)), levels)
        }

        private fun enchantments() = RegistryAccess.registryAccess().getRegistry(RegistryKey.ENCHANTMENT)

        private fun refresh(item: ItemStack): ItemStack {
            return SMPRPG.getService(ItemService::class.java).ensureItemStackUpdated(item) ?: item
        }
    }
}
