package xyz.devvydont.smprpg.enchantments.definitions

import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys
import io.papermc.paper.registry.tag.TagKey
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Color
import org.bukkit.attribute.Attribute
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.Listener
import org.bukkit.inventory.EquipmentSlotGroup
import org.bukkit.inventory.ItemType
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.enchantments.CustomEnchantment
import xyz.devvydont.smprpg.enchantments.EnchantmentRarity
import xyz.devvydont.smprpg.enchantments.boostByEnchantment
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

class CalamityEnchantment(id: String) : CustomEnchantment(id), Listener {
    override val displayName: Component get() = ComponentUtils.create("Calamity")
    override val description: Component get() = ComponentUtils.merge(
            ComponentUtils.create("Increases damage by "),
            ComponentUtils.create(
                "+" + getPercentDamageIncreaseForLowPlayer(level) + "%",
                NamedTextColor.GREEN
            ),
            ComponentUtils.create(" when you are below "),
            ComponentUtils.create(
                getPercentDamageIncreaseForLowPlayer(level).toString() + "%",
                NamedTextColor.GREEN
            ),
            ComponentUtils.create(" of your maximum health")
        )
    override val scrollBindingColor: Color get() = Color.fromRGB(163, 0, 0)

    override val itemTypeTag: TagKey<ItemType> get()           = ItemTypeTagKeys.ENCHANTABLE_CHEST_ARMOR
    override val maxLevel: Int get()                           = 5
    override val weight: Int get()                             = EnchantmentRarity.UNCOMMON.weight
    override val equipmentSlotGroup: EquipmentSlotGroup? get() = EquipmentSlotGroup.CHEST
    override val skillRequirement: Int get()                   = 46

    @EventHandler
    @Suppress("unused")
    private fun onDealDamageWithCalamity(event: DamageCalculationEvent) {
        if (event.dealer !is LivingEntity)
            return
        val chestplate = event.dealer.equipment?.chestplate
            ?: return
        val level = chestplate.getEnchantmentLevel(enchantment)
        if (level <= 0)
            return
        if (event.dealer is Player && !isEnchantmentActive(chestplate, SMPRPG.getService(EntityService::class.java).getPlayerInstance(event.dealer)))
            return

        val maxHealth = event.dealer.getAttribute(Attribute.MAX_HEALTH)?.value
            ?: return
        if (event.dealer.health / maxHealth * 100 <= HEALTH_THRESHOLD)
            event.boostByEnchantment(getPercentDamageIncreaseForLowPlayer(level).toDouble())
    }

    companion object {
        fun getPercentDamageIncreaseForLowPlayer(level: Int): Int { return level * 10 }
        var HEALTH_THRESHOLD: Int = 50
    }
}
