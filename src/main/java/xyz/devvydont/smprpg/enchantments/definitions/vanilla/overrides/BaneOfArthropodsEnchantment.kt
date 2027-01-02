package xyz.devvydont.smprpg.enchantments.definitions.vanilla.overrides

import io.papermc.paper.registry.RegistryKey
import io.papermc.paper.registry.TypedKey
import io.papermc.paper.registry.keys.EnchantmentKeys
import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys
import io.papermc.paper.registry.set.RegistryKeySet
import io.papermc.paper.registry.set.RegistrySet
import io.papermc.paper.registry.tag.TagKey
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Color
import org.bukkit.enchantments.Enchantment
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.inventory.EquipmentSlotGroup
import org.bukkit.inventory.ItemType
import xyz.devvydont.smprpg.enchantments.EnchantmentRarity
import xyz.devvydont.smprpg.enchantments.boostAgainst
import xyz.devvydont.smprpg.enchantments.definitions.vanilla.VanillaEnchantment
import xyz.devvydont.smprpg.entity.MobType
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.services.EnchantmentService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

class BaneOfArthropodsEnchantment(key: TypedKey<Enchantment>) : VanillaEnchantment(key), Listener {
    override val displayName: Component get() = ComponentUtils.create("Bane of Arthropods")
    override val description: Component
        get() = ComponentUtils.merge(
            ComponentUtils.create("Increases damage dealt by "),
            ComponentUtils.create(
                "+" + getPercentageIncrease(level) + "%",
                NamedTextColor.GREEN
            ),
            ComponentUtils.create(" against "),
            ComponentUtils.create("arthropods", NamedTextColor.RED)
        )
    override val scrollBindingColor: Color get() = Color.fromRGB(171, 112, 56)

    override val itemTypeTag: TagKey<ItemType> get()          = ItemTypeTagKeys.ENCHANTABLE_WEAPON
    override val maxLevel: Int get()                          = 10
    override val weight: Int get()                            = EnchantmentRarity.COMMON.weight
    override val equipmentSlotGroup: EquipmentSlotGroup get() = EquipmentSlotGroup.MAINHAND
    override val skillRequirement: Int get()                  = 0

    override val conflictingEnchantments: RegistryKeySet<Enchantment>
        /**
         * A set of enchantments that this enchantment conflicts with.
         * If there are none, this enchantment has no conflicts
         *
         * @return
         */
        get() = RegistrySet.keySet(
            RegistryKey.ENCHANTMENT,
            EnchantmentKeys.SMITE,
            EnchantmentService.BLESSED.typedKey,
            EnchantmentService.DAMNED.typedKey,
            EnchantmentService.GENESIS.typedKey,
            EnchantmentService.VIGILANTE.typedKey,
            EnchantmentService.MUFFLE.typedKey
        )

    @EventHandler
    @Suppress("unused")
    private fun onDamageArthropod(event: DamageCalculationEvent) = event.boostAgainst(MobType.ARTHROPOD, this, ::getPercentageIncrease)

    companion object {
        fun getPercentageIncrease(level: Int): Int {
            return SmiteEnchantment.getPercentageIncrease(level)
        }
    }
}
