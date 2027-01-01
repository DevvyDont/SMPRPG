package xyz.devvydont.smprpg.enchantments.definitions

import io.papermc.paper.registry.RegistryKey
import io.papermc.paper.registry.keys.tags.ItemTypeTagKeys
import io.papermc.paper.registry.set.RegistryKeySet
import io.papermc.paper.registry.set.RegistrySet
import io.papermc.paper.registry.tag.TagKey
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import org.bukkit.Bukkit
import org.bukkit.Color
import org.bukkit.NamespacedKey
import org.bukkit.attribute.Attribute
import org.bukkit.attribute.AttributeModifier
import org.bukkit.enchantments.Enchantment
import org.bukkit.entity.Player
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerMoveEvent
import org.bukkit.event.server.ServerLoadEvent
import org.bukkit.inventory.EquipmentSlotGroup
import org.bukkit.inventory.ItemType
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.SMPRPG.Companion.plugin
import xyz.devvydont.smprpg.enchantments.CustomEnchantment
import xyz.devvydont.smprpg.enchantments.EnchantmentRarity
import xyz.devvydont.smprpg.enchantments.ScrollColor
import xyz.devvydont.smprpg.services.EnchantmentService
import xyz.devvydont.smprpg.services.EntityService
import xyz.devvydont.smprpg.services.ItemService.Companion.blueprint
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.time.TickTime

class VoidstridingBlessing(id: String) : CustomEnchantment(id), Listener {
    override val displayName: Component get() = ComponentUtils.create("Blessing of Voidstriding", NamedTextColor.YELLOW)
    override val description: Component get() = ComponentUtils.merge(ComponentUtils.create("Instead of falling through the void, you will glide."))
    override val enchantColor: TextColor get()   = NamedTextColor.YELLOW
    override val scrollColor: Color get()        = ScrollColor.BLESSING.color
    override val scrollBindingColor: Color get() = Color.fromRGB(161, 255, 106)

    override val maxLevel: Int get() = 1
    override val weight: Int get() = EnchantmentRarity.BLESSING.weight
    override val isBlessing: Boolean get() = true
    override val itemTypeTag: TagKey<ItemType> get() = ItemTypeTagKeys.ENCHANTABLE_FOOT_ARMOR
    override val equipmentSlotGroup: EquipmentSlotGroup? get() = EquipmentSlotGroup.FEET
    override val skillRequirement: Int get() = 50

    override val conflictingEnchantments: RegistryKeySet<Enchantment>
        get() = RegistrySet.keySet(
            RegistryKey.ENCHANTMENT,
            EnchantmentService.KEEPING_BLESSING.typedKey,
            EnchantmentService.MERCY_BLESSING.typedKey,
            EnchantmentService.TELEKINESIS_BLESSING.typedKey,
            EnchantmentService.REPLENISHING.typedKey,
            EnchantmentService.IGNORANCE_BLESSING.typedKey
        )

    private fun damageBoots(player: Player) {
        val boots = player.equipment.boots
        if (boots != null) {
            if (playerHasAttributeActive(player)) {
                boots.damage(1, player)
                blueprint(boots).updateItemData(boots)
            }
        }
    }

    private fun playerHasAttributeActive(player: Player): Boolean {
        val attributeInstance = player.getAttribute(Attribute.GRAVITY)
        if (attributeInstance == null) return false

        return attributeInstance.getModifier(Companion.key) != null
    }

    private fun isWearingActiveBoots(player: Player): Boolean {
        val boots = player.inventory.boots ?: return false
        if (boots.getEnchantmentLevel(enchantment) == 0)
            return false

        return isEnchantmentActive(boots, SMPRPG.getService(EntityService::class.java).getPlayerInstance(player))
    }

    @EventHandler(priority = EventPriority.LOW, ignoreCancelled = true)
    @Suppress("unused")
    private fun onTouchVoid(event: PlayerMoveEvent) {
        val player = event.player
        val gravity = player.getAttribute(Attribute.GRAVITY) ?: return
        if (event.to.y > player.world.minHeight || !isWearingActiveBoots(player)) {
            gravity.removeModifier(Companion.key)
            return
        }

        val isFalling = event.to.y < event.from.y
        if (!isFalling || gravity.getModifier(Companion.key) != null)
            return

        player.velocity = player.velocity.setY(0)
        gravity.addTransientModifier(AttributeModifier(Companion.key, -1.0, AttributeModifier.Operation.MULTIPLY_SCALAR_1))
    }

    @EventHandler(priority = EventPriority.LOWEST)
    fun onServerLaunch(event: ServerLoadEvent?) {
        Bukkit.getScheduler().runTaskTimer(plugin, Runnable {
            for (player in Bukkit.getOnlinePlayers()) {
                damageBoots(player)
            }
        }, TickTime.INSTANTANEOUSLY, TickTime.seconds(1))
    }

    companion object {
        private val key = NamespacedKey("smprpg", "voidstriding_mult")
    }
}
