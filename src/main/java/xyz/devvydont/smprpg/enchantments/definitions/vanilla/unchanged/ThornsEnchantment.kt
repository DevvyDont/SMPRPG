package xyz.devvydont.smprpg.enchantments.definitions.vanilla.unchanged

import io.papermc.paper.registry.TypedKey
import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys
import io.papermc.paper.registry.tag.TagKey
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Color
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.LivingEntity
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.inventory.ItemType
import xyz.devvydont.smprpg.enchantments.EnchantmentRarity
import xyz.devvydont.smprpg.enchantments.EnchantmentUtil
import xyz.devvydont.smprpg.enchantments.definitions.vanilla.UnchangedEnchantment
import xyz.devvydont.smprpg.events.damage.DamageCalculationEvent
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import org.bukkit.event.entity.EntityDamageEvent.DamageCause

class ThornsEnchantment(key: TypedKey<Enchantment>) : UnchangedEnchantment(key), Listener {
    override val displayName: Component get() = ComponentUtils.create("Thorns")
    override val description: Component get() = ComponentUtils.merge(
            ComponentUtils.create("Provides a "),
            ComponentUtils.create(
                getReflectChance(level).toString() + "%",
                NamedTextColor.GREEN
            ),
            ComponentUtils.create(" chance to reflect "),
            ComponentUtils.create(getReflectDamage(level).toString(), NamedTextColor.RED),
            ComponentUtils.create(" damage when hurt")
        )
    override val scrollBindingColor: Color get() = Color.fromRGB(0, 102, 0)

    override val itemTypeTag: TagKey<ItemType> get() = ItemTypeTagKeys.ENCHANTABLE_ARMOR
    override val weight: Int get() = EnchantmentRarity.COMMON.weight
    override val skillRequirement: Int get() = 26

    /** The dealer is whoever wears the thorns. Guardians have thorns without the enchantment. */
    @EventHandler(priority = EventPriority.LOW)
    @Suppress("unused")
    private fun onThornsDamage(event: DamageCalculationEvent) {
        if (event.cause != DamageCause.THORNS || event.dealer !is LivingEntity)
            return
        if (event.damaged is Player && event.dealer is Player) {
            event.isCancelled = true
            return
        }
        val level = EnchantmentUtil.getWornEnchantLevel(enchantment, event.dealer.equipment)
        event.base = if (level > 0) getReflectDamage(level).toDouble() else DAMAGE_WITHOUT_ENCHANTMENT
    }

    companion object {
        private const val DAMAGE_WITHOUT_ENCHANTMENT = 20.0

        fun getReflectChance(level: Int): Int {
            return level * 15
        }

        fun getReflectDamage(level: Int): Int {
            return level * level * 20
        }
    }
}
