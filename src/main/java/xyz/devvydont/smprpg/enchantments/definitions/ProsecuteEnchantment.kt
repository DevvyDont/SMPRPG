package xyz.devvydont.smprpg.enchantments.definitions

import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys
import io.papermc.paper.registry.tag.TagKey
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Color
import org.bukkit.attribute.Attribute
import org.bukkit.entity.LivingEntity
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

class ProsecuteEnchantment(id: String) : CustomEnchantment(id), Listener {
    override val displayName: Component get() = ComponentUtils.create("Prosecute")
    override val description: Component get() = ComponentUtils.merge(
            ComponentUtils.create("Increases damage by "),
            ComponentUtils.create(
                "+" + getPercentDamageIncreaseForHighEnemy(level) + "%",
                NamedTextColor.GREEN
            ),
            ComponentUtils.create(" for enemies over "),
            ComponentUtils.create(
                "$HEALTH_THRESHOLD%",
                NamedTextColor.GREEN
            ),
            ComponentUtils.create(" of their maximum health")
        )
    override val scrollBindingColor: Color get() = Color.fromRGB(157, 189, 89)

    override val itemTypeTag: TagKey<ItemType> get() = ItemTypeTagKeys.ENCHANTABLE_WEAPON
    override val maxLevel: Int get() = 5
    override val weight: Int get() = EnchantmentRarity.UNCOMMON.weight
    override val equipmentSlotGroup: EquipmentSlotGroup? get() = EquipmentSlotGroup.HAND
    override val skillRequirement: Int get() = 10

    @EventHandler
    @Suppress("unused")
    private fun onDealDamageWithProsecute(event: DamageCalculationEvent) {
        if (event.damaged !is LivingEntity)
            return
        val maxHealth = event.damaged.getAttribute(Attribute.MAX_HEALTH)?.value
            ?: return
        if (event.damaged.health / maxHealth * 100 < HEALTH_THRESHOLD)
            return

        val level = strongestWeaponLevel(event.dealer)
        if (level > 0)
            event.boostByEnchantment(getPercentDamageIncreaseForHighEnemy(level).toDouble())
    }

    companion object {
        fun getPercentDamageIncreaseForHighEnemy(level: Int): Int { return level * 15 }
        var HEALTH_THRESHOLD: Int = 50
    }
}
