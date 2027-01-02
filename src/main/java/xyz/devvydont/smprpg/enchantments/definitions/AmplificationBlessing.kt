package xyz.devvydont.smprpg.enchantments.definitions

import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys
import io.papermc.paper.registry.tag.TagKey
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import org.bukkit.Color
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.inventory.EquipmentSlotGroup
import org.bukkit.inventory.ItemType
import xyz.devvydont.smprpg.enchantments.CustomEnchantment
import xyz.devvydont.smprpg.enchantments.EnchantmentRarity
import xyz.devvydont.smprpg.enchantments.ScrollColor
import xyz.devvydont.smprpg.enchantments.boostByEnchantment
import xyz.devvydont.smprpg.enchantments.weaponLevel
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

class AmplificationBlessing(id: String) : CustomEnchantment(id), Listener {

    override val displayName: Component get() = ComponentUtils.create("Blessing of Amplification", NamedTextColor.YELLOW)
    override val description: Component
        get() = ComponentUtils.merge(
        ComponentUtils.create("Increases damage by "),
        ComponentUtils.create(
            "+" + getDamageIncrease(level) + "%",
            NamedTextColor.GREEN
        )
    )
    override val enchantColor: TextColor get()   = NamedTextColor.YELLOW
    override val scrollColor: Color get()        = ScrollColor.BLESSING.color
    override val scrollBindingColor: Color get() = Color.fromRGB(255, 95, 184)

    override val itemTypeTag: TagKey<ItemType> get()           = ItemTypeTagKeys.ENCHANTABLE_WEAPON
    override val maxLevel: Int get()                           = 5
    override val weight: Int get()                             = EnchantmentRarity.BLESSING.weight
    override val isBlessing: Boolean get()                     = true
    override val equipmentSlotGroup: EquipmentSlotGroup? get() = EquipmentSlotGroup.MAINHAND
    override val skillRequirement: Int get()                   = 0

    @EventHandler
    @Suppress("unused")
    private fun onDamageLiving(event: DamageCalculationEvent) {
        val level = weaponLevel(event.dealer)
        if (level > 0)
            event.boostByEnchantment(getDamageIncrease(level).toDouble())
    }

    companion object {
        fun getDamageIncrease(level: Int): Int { return level * 20 }
    }
}
