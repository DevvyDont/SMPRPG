package xyz.devvydont.smprpg.enchantments.definitions

import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys
import io.papermc.paper.registry.tag.TagKey
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Color
import org.bukkit.entity.AbstractArrow
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.inventory.EquipmentSlotGroup
import org.bukkit.inventory.ItemType
import xyz.devvydont.smprpg.enchantments.CustomEnchantment
import xyz.devvydont.smprpg.enchantments.EnchantmentRarity
import xyz.devvydont.smprpg.enchantments.boostByEnchantment
import xyz.devvydont.smprpg.enchantments.strongestWeaponLevel
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

class SnipeEnchantment(id: String) : CustomEnchantment(id), Listener {
    override val displayName: Component get() = ComponentUtils.create("Snipe")
    override val description: Component get() = ComponentUtils.merge(
            ComponentUtils.create("Increases damage by "),
            ComponentUtils.create(
                "+" + getDamageIncreasePercentPerBlock(level) + "%",
                NamedTextColor.GREEN
            ),
            ComponentUtils.create(" for every block the arrow travels")
        )
    override val scrollBindingColor: Color get() = Color.fromRGB(56, 56, 56)

    override val itemTypeTag: TagKey<ItemType> get()           = ItemTypeTagKeys.ENCHANTABLE_BOW
    override val maxLevel: Int get()                           = 3
    override val weight: Int get()                             = EnchantmentRarity.RARE.weight
    override val equipmentSlotGroup: EquipmentSlotGroup? get() = EquipmentSlotGroup.HAND
    override val skillRequirement: Int get()                   = 36

    @EventHandler
    @Suppress("unused")
    private fun onArrowHit(event: DamageCalculationEvent) {
        if (event.dealer == null || event.projectile !is AbstractArrow)
            return
        val distance = event.dealer.location.distance(event.projectile.location)

        val level = strongestWeaponLevel(event.dealer)
        if (level > 0)
            event.boostByEnchantment(getDamageIncreasePercentPerBlock(level) * distance)
    }

    companion object {
        fun getDamageIncreasePercentPerBlock(level: Int): Int {
            return when (level) {
                0 -> 0
                1 -> 1
                2 -> 3
                3 -> 5
                else -> getDamageIncreasePercentPerBlock(3) + 2 * level
            }
        }
    }
}
