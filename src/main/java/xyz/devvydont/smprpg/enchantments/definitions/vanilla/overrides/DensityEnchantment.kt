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
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.inventory.EquipmentSlotGroup
import org.bukkit.inventory.ItemType
import xyz.devvydont.smprpg.enchantments.EnchantmentRarity
import xyz.devvydont.smprpg.enchantments.definitions.vanilla.VanillaEnchantment
import xyz.devvydont.smprpg.enchantments.weaponLevel
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

class DensityEnchantment(key: TypedKey<Enchantment>) : VanillaEnchantment(key), Listener {
    override val displayName: Component get() = ComponentUtils.create("Density")
    override val description: Component get() = ComponentUtils.merge(
            ComponentUtils.create("Increases damage dealt by "),
            ComponentUtils.create("+" + getDamagePerBlock(level), NamedTextColor.GREEN),
            ComponentUtils.create(" per block fallen")
        )
    override val scrollBindingColor: Color get() = Color.fromRGB(117, 117, 117)

    override val itemTypeTag: TagKey<ItemType> get()           = ItemTypeTagKeys.ENCHANTABLE_MACE
    override val maxLevel: Int get()                           = 5
    override val weight: Int get()                             = EnchantmentRarity.RARE.weight
    override val equipmentSlotGroup: EquipmentSlotGroup? get() = EquipmentSlotGroup.MAINHAND
    override val skillRequirement: Int get()                   = 30

    @EventHandler
    @Suppress("unused")
    private fun onFallingMaceDamage(event: DamageCalculationEvent) {
        if (event.dealer !is Player || event.dealer.fallDistance <= SAFE_FALL)
            return
        val level = weaponLevel(event.dealer, EquipmentSlotGroup.MAINHAND)
        if (level > 0)
            event.addDamage(getDamagePerBlock(level) * event.dealer.fallDistance.toDouble())
    }

    override val conflictingEnchantments: RegistryKeySet<Enchantment>
        /**
         * A set of enchantments that this enchantment conflicts with.
         * If there are none, this enchantment has no conflicts
         *
         * @return
         */
        get() = RegistrySet.keySet(
            RegistryKey.ENCHANTMENT,
            EnchantmentKeys.BREACH
        )

    companion object {
        /** Falls up to this many blocks don't count. */
        private const val SAFE_FALL = 3.0

        fun getDamagePerBlock(level: Int): Int {
            return when (level) {
                0 -> 0
                1 -> 1
                2 -> 3
                3 -> 6
                4 -> 8
                5 -> 10
                else -> getDamagePerBlock(5) + (level - 5) * 5
            }
        }
    }
}
