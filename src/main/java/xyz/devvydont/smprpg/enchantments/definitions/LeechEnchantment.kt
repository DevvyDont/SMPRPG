package xyz.devvydont.smprpg.enchantments.definitions

import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys
import io.papermc.paper.registry.tag.TagKey
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Color
import org.bukkit.Sound
import org.bukkit.attribute.Attribute
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.event.entity.EntityRegainHealthEvent
import org.bukkit.inventory.EquipmentSlotGroup
import org.bukkit.inventory.ItemType
import xyz.devvydont.smprpg.enchantments.CustomEnchantment
import xyz.devvydont.smprpg.enchantments.EnchantmentRarity
import xyz.devvydont.smprpg.enchantments.weaponLevel
import xyz.devvydont.smprpg.events.damage.DamageDealtEvent
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

class LeechEnchantment(id: String) : CustomEnchantment(id), Listener {
    override val displayName: Component get() = ComponentUtils.create("Leech")
    override val description: Component get() = ComponentUtils.merge(
            ComponentUtils.create("Heal "),
            ComponentUtils.create(
                "+" + getLifestealPercent(level) + "%",
                NamedTextColor.GREEN
            ),
            ComponentUtils.create(" of max health when hurting an enemy")
        )
    override val scrollBindingColor: Color get() = Color.fromRGB(74, 0, 14)

    override val itemTypeTag: TagKey<ItemType> get()           = ItemTypeTagKeys.ENCHANTABLE_WEAPON
    override val maxLevel: Int get()                           = 5
    override val weight: Int get()                             = EnchantmentRarity.UNCOMMON.weight
    override val equipmentSlotGroup: EquipmentSlotGroup? get() = EquipmentSlotGroup.MAINHAND
    override val skillRequirement: Int get()                   = 15

    @EventHandler
    @Suppress("unused")
    private fun onPlayerLeechedEntity(event: DamageDealtEvent) {
        if (event.dealer !is Player)
            return
        val level = weaponLevel(event.dealer)
        val maxHealth = event.dealer.getAttribute(Attribute.MAX_HEALTH)?.value
        if (level <= 0 || maxHealth == null)
            return
        event.dealer.heal(getLifestealPercent(level) / 100.0 * maxHealth, EntityRegainHealthEvent.RegainReason.CUSTOM)
        event.dealer.world.playSound(event.damaged, Sound.BLOCK_LAVA_POP, .3f, 1.75f)
    }

    companion object {
        fun getLifestealPercent(level: Int): Double {
            return when (level) {
                1 -> 0.2
                2 -> 0.35
                3 -> 0.65
                4 -> 0.95
                5 -> 1.25
                6 -> 1.60
                7 -> 2.0
                else -> level * .25 + getLifestealPercent(5)
            }
        }
    }
}
