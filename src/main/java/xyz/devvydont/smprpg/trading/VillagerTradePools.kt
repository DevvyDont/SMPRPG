package xyz.devvydont.smprpg.trading

import io.papermc.paper.registry.RegistryKey
import io.papermc.paper.registry.tag.TagKey
import net.kyori.adventure.key.Key
import org.bukkit.Material
import org.bukkit.entity.Villager.Profession
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.MerchantRecipe
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.trading.VillagerOffer.Companion.custom
import xyz.devvydont.smprpg.trading.VillagerOffer.Companion.enchanted
import xyz.devvydont.smprpg.trading.VillagerOffer.Companion.enchantedBook
import xyz.devvydont.smprpg.trading.VillagerOffer.Companion.plain
import xyz.devvydont.smprpg.trading.VillagerOffer.Companion.unenchanted

/**
 * Every offer a villager can roll when reaching a level, and how many of them it picks.
 */
class VillagerTradePool(private val picks: Int, private val offers: List<VillagerOffer>) {

    fun roll(): List<MerchantRecipe> {
        return offers.shuffled().take(picks).map(VillagerOffer::toRecipe)
    }
}

/**
 * The villager trades that replace vanilla's. Any profession and level that is not listed keeps its vanilla trades.
 */
object VillagerTradePools {

    private const val FREQUENT = 16
    private const val STANDARD = 12
    private const val SCARCE = 3

    /** In gold coins. Each tool a villager offers rolls its own price. */
    private val TITANIUM_TOOL_PRICE = 15..25

    private val TOOL_LOOT_ENCHANTMENTS = TagKey.create(RegistryKey.ENCHANTMENT, Key.key("smprpg", "tool_loot_enchantments"))
    private val TOOL_UTILITY_ENCHANTMENTS = TagKey.create(RegistryKey.ENCHANTMENT, Key.key("smprpg", "tool_utility_enchantments"))

    private val SMITH_APPRENTICE_WORK = listOf(
        exchanges(plain(Material.COAL, 15), silver(3), 2, FREQUENT),
        exchanges(plain(Material.COPPER_INGOT, 8), silver(4), 2, FREQUENT),
        exchanges(custom(CustomItemType.TIN_INGOT, 6), silver(3), 2, FREQUENT),
        exchanges(custom(CustomItemType.SILVER_INGOT, 4), silver(5), 3, FREQUENT)
    )

    private val SMITH_JOURNEYMAN_WORK = listOf(
        exchanges(plain(Material.IRON_INGOT, 4), silver(3), 5),
        exchanges(plain(Material.GOLD_INGOT, 3), silver(5), 7),
        sells(emeralds(36), plain(Material.BELL), 5)
    )

    private val SMITH_ALLOY_WORK = listOf(
        exchanges(custom(CustomItemType.STEEL_INGOT, 6), silver(8), 10),
        exchanges(custom(CustomItemType.ROSE_GOLD_INGOT, 4), silver(21), 15),
        exchanges(custom(CustomItemType.MITHRIL_INGOT, 32), silver(72), 10)
    )

    private val REPAIR_CORE = VillagerOffer(
        gold(10), unenchanted(custom(CustomItemType.RARE_REPAIR_CORE)), 2, 30, PriceSensitivity.LOW
    )

    private val ARMORER = listOf(
        VillagerTradePool(2, SMITH_APPRENTICE_WORK + listOf(
            sells(emeralds(7), plain(Material.IRON_LEGGINGS), 1),
            sells(emeralds(4), plain(Material.IRON_BOOTS), 1),
            sells(emeralds(5), plain(Material.IRON_HELMET), 1),
            sells(emeralds(9), plain(Material.IRON_CHESTPLATE), 1)
        )),
        VillagerTradePool(2, SMITH_JOURNEYMAN_WORK + listOf(
            sells(emeralds(1), plain(Material.CHAINMAIL_BOOTS), 5),
            sells(emeralds(3), plain(Material.CHAINMAIL_LEGGINGS), 5)
        )),
        VillagerTradePool(2, SMITH_ALLOY_WORK + listOf(
            exchanges(plain(Material.LAVA_BUCKET), emeralds(1), 20),
            exchanges(plain(Material.DIAMOND), emeralds(1), 20),
            sells(emeralds(1), plain(Material.CHAINMAIL_HELMET), 10),
            sells(emeralds(4), plain(Material.CHAINMAIL_CHESTPLATE), 10),
            sells(emeralds(5), plain(Material.SHIELD), 10)
        )),
        VillagerTradePool(2, listOf(
            sellsEnchanted(emeralds(14), custom(CustomItemType.TITANIUM_LEGGINGS), 15),
            sellsEnchanted(emeralds(8), custom(CustomItemType.TITANIUM_BOOTS), 15)
        )),
        VillagerTradePool(2, listOf(
            REPAIR_CORE,
            sellsEnchanted(emeralds(8), custom(CustomItemType.TITANIUM_HELMET), 30),
            sellsEnchanted(emeralds(16), custom(CustomItemType.TITANIUM_CHESTPLATE), 30)
        ))
    )

    private val TOOLSMITH = listOf(
        VillagerTradePool(4, SMITH_APPRENTICE_WORK + listOf(
            plain(Material.COPPER_AXE),
            custom(CustomItemType.COPPER_HATCHET),
            plain(Material.COPPER_HOE),
            plain(Material.COPPER_PICKAXE),
            plain(Material.COPPER_SHOVEL)
        ).map { sells(silver(10), it, 2) } + toolSet(
            silver(16), 3, CustomItemType.SILVER_AXE, CustomItemType.SILVER_HATCHET, CustomItemType.SILVER_HOE,
            CustomItemType.SILVER_PICKAXE, CustomItemType.SILVER_SHOVEL
        ) + toolSet(
            silver(8), 2, CustomItemType.TIN_AXE, CustomItemType.TIN_HATCHET, CustomItemType.TIN_HOE,
            CustomItemType.TIN_PICKAXE, CustomItemType.TIN_SHOVEL
        )),
        VillagerTradePool(2, SMITH_JOURNEYMAN_WORK),
        VillagerTradePool(4, SMITH_ALLOY_WORK + listOf(
            exchanges(plain(Material.FLINT, 30), silver(1), 20),
            sellsEnchanted(gold(1), plain(Material.IRON_AXE), 10),
            sellsEnchanted(gold(1), plain(Material.IRON_SHOVEL), 10),
            sellsEnchanted(gold(1), plain(Material.IRON_PICKAXE), 10)
        ) + toolSet(
            silver(48), 15, CustomItemType.BRONZE_AXE, CustomItemType.BRONZE_HATCHET, CustomItemType.BRONZE_HOE,
            CustomItemType.BRONZE_PICKAXE, CustomItemType.BRONZE_SHOVEL
        ) + toolSet(
            silver(60), 20, CustomItemType.ROSE_GOLD_AXE, CustomItemType.ROSE_GOLD_HATCHET, CustomItemType.ROSE_GOLD_HOE,
            CustomItemType.ROSE_GOLD_PICKAXE, CustomItemType.ROSE_GOLD_SHOVEL
        )),
        VillagerTradePool(4, listOf(
            VillagerOffer(gold(10), enchantedBook(TOOL_LOOT_ENCHANTMENTS), STANDARD, 30, PriceSensitivity.HIGH),
            VillagerOffer(gold(10), enchantedBook(TOOL_UTILITY_ENCHANTMENTS), STANDARD, 30, PriceSensitivity.HIGH),
            exchanges(custom(CustomItemType.TITANIUM_INGOT, 8), gold(1), 30)
        )),
        VillagerTradePool(4, toolSet(
            gold(TITANIUM_TOOL_PRICE), 30, CustomItemType.TITANIUM_AXE, CustomItemType.TITANIUM_HATCHET, CustomItemType.TITANIUM_HOE,
            CustomItemType.TITANIUM_PICKAXE, CustomItemType.TITANIUM_SHOVEL
        ) + REPAIR_CORE)
    )

    private val WEAPONSMITH = listOf(
        VillagerTradePool(2, SMITH_APPRENTICE_WORK + listOf(
            sells(emeralds(3), plain(Material.IRON_AXE), 1),
            VillagerOffer(emeralds(2), enchanted(plain(Material.IRON_SWORD)), STANDARD, 1, PriceSensitivity.HIGH)
        )),
        VillagerTradePool(2, SMITH_JOURNEYMAN_WORK),
        VillagerTradePool(2, SMITH_ALLOY_WORK + exchanges(plain(Material.FLINT, 24), emeralds(1), 20)),
        VillagerTradePool(2, listOf(
            sellsEnchanted(emeralds(12), custom(CustomItemType.STEEL_AXE), 15),
            exchanges(plain(Material.DIAMOND), emeralds(1), 30)
        )),
        VillagerTradePool(2, listOf(
            REPAIR_CORE,
            sellsEnchanted(emeralds(8), custom(CustomItemType.TITANIUM_SWORD), 30)
        ))
    )

    private const val FARMER_SEED_LEVEL = 2
    private val FARMER_SEEDS = VillagerTradePool(2, listOf(
        exchanges(plain(Material.PUMPKIN, 6), emeralds(1), 10),
        exchanges(emeralds(1), plain(Material.PUMPKIN_PIE, 4), 5),
        exchanges(emeralds(1), plain(Material.APPLE, 4), 5, FREQUENT),
        exchanges(emeralds(1), custom(CustomItemType.CABBAGE_SEEDS), 5, FREQUENT),
        exchanges(emeralds(1), custom(CustomItemType.ONION), 5, FREQUENT),
        exchanges(emeralds(1), custom(CustomItemType.RICE), 5, FREQUENT),
        exchanges(emeralds(1), custom(CustomItemType.TOMATO_SEEDS), 5, FREQUENT)
    ))

    /**
     * @return The pool that replaces vanilla's trades, or null when vanilla's trades should be kept.
     */
    fun find(profession: Profession, level: Int): VillagerTradePool? {
        return when (profession) {
            Profession.ARMORER -> ARMORER.getOrNull(level - 1)
            Profession.TOOLSMITH -> TOOLSMITH.getOrNull(level - 1)
            Profession.WEAPONSMITH -> WEAPONSMITH.getOrNull(level - 1)
            Profession.FARMER -> FARMER_SEEDS.takeIf { level == FARMER_SEED_LEVEL }
            else -> null
        }
    }

    private fun emeralds(amount: Int) = plain(Material.EMERALD, amount)
    private fun silver(amount: Int) = custom(CustomItemType.SILVER_COIN, amount)
    private fun gold(amount: Int) = custom(CustomItemType.GOLD_COIN, amount)
    private fun gold(amounts: IntRange): () -> ItemStack = { gold(amounts.random())() }

    /** An everyday exchange whose price barely moves with demand. */
    private fun exchanges(cost: () -> ItemStack, payment: () -> ItemStack, experience: Int, maxUses: Int = STANDARD): VillagerOffer {
        return VillagerOffer(cost, unenchanted(payment), maxUses, experience, PriceSensitivity.LOW)
    }

    /** Gear, whose price reacts strongly to reputation and demand. */
    private fun sells(cost: () -> ItemStack, item: () -> ItemStack, experience: Int): VillagerOffer {
        return VillagerOffer(cost, unenchanted(item), STANDARD, experience, PriceSensitivity.HIGH)
    }

    private fun sellsEnchanted(cost: () -> ItemStack, item: () -> ItemStack, experience: Int): VillagerOffer {
        return VillagerOffer(cost, enchanted(item), SCARCE, experience, PriceSensitivity.HIGH)
    }

    private fun toolSet(cost: () -> ItemStack, experience: Int, vararg tools: CustomItemType): List<VillagerOffer> {
        return tools.map { sells(cost, custom(it), experience) }
    }
}
