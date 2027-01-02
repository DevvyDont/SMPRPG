package xyz.devvydont.smprpg.services

import com.google.common.collect.HashMultimap
import com.google.common.collect.Multimap
import io.papermc.paper.datacomponent.DataComponentTypes
import io.papermc.paper.datacomponent.item.ItemAttributeModifiers
import org.bukkit.Bukkit
import org.bukkit.NamespacedKey
import org.bukkit.attribute.AttributeModifier
import org.bukkit.entity.Entity
import org.bukkit.entity.LivingEntity
import org.bukkit.event.EventHandler
import org.bukkit.event.EventPriority
import org.bukkit.event.Listener
import org.bukkit.event.player.PlayerJoinEvent
import org.bukkit.event.player.PlayerQuitEvent
import org.bukkit.inventory.EquipmentSlot
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ItemMeta
import org.bukkit.persistence.PersistentDataContainer
import org.bukkit.persistence.PersistentDataType
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.SMPRPG.Companion.plugin
import xyz.devvydont.smprpg.attribute.*
import xyz.devvydont.smprpg.attribute.listeners.GearAttributeListener
import java.util.function.Consumer
import xyz.devvydont.smprpg.lifecycle.Lifecycle
import xyz.devvydont.smprpg.util.time.TickTime
import java.util.UUID

/**
 * The one way to work with attributes, whether Minecraft knows about them or we made them up.
 *
 * Custom attributes only live in memory. Everything that gives one applies it again when it is needed: mobs and players set
 * their base values in [LeveledEntity.setup][xyz.devvydont.smprpg.entity.base.LeveledEntity], [updateGear] adds what they wear,
 * and permanent bonuses such as skills must be added in a [PlayerJoinEvent]. Vanilla attributes are saved by Minecraft.
 *
 * Mobs are forgotten when they are removed or unloaded. Players keep their attributes until they quit, including while they are
 * dead or change worlds.
 */
class AttributeService : IService, Listener {

    private val customAttributes = HashMap<UUID, CustomAttributes>()

    override fun setup(lifecycle: Lifecycle) {
        lifecycle.listen(GearAttributeListener(this))
        lifecycle.every(FORGET_INTERVAL, FORGET_INTERVAL) { forgetMissingEntities() }
        lifecycle.onClose { customAttributes.clear() }
    }

    /** Returns null if the entity doesn't have this attribute. */
    fun getAttribute(target: LivingEntity, wrapper: AttributeWrapper): LiveAttribute? {
        val vanilla = wrapper.wrappedAttribute ?: return customAttributes[target.uniqueId]?.get(wrapper)
        return target.getAttribute(vanilla)?.let(::VanillaAttribute)
    }

    /** Gives the entity this attribute if it doesn't have it yet. */
    fun getOrCreateAttribute(target: LivingEntity, wrapper: AttributeWrapper): LiveAttribute {
        val vanilla = wrapper.wrappedAttribute ?: return customAttributesOf(target).getOrCreate(wrapper)
        if (target.getAttribute(vanilla) == null)
            target.registerAttribute(vanilla)

        return checkNotNull(getAttribute(target, wrapper)) { "${target.name} can't have the $vanilla attribute!" }
    }

    /**
     * Applies the custom attributes of everything the entity wears and holds. This looks at all gear instead of only what changed,
     * because Minecraft doesn't report the gear of a mob again when its chunk was only inactive.
     */
    fun updateGear(entity: LivingEntity) {
        val equipment = entity.equipment ?: return
        val modifiers = HashMultimap.create<AttributeWrapper, AttributeModifier>()
        for (slot in EquipmentSlot.entries.filter(entity::canUseEquipmentSlot))
            for ((attribute, modifier) in getCustomAttributeModifiers(equipment.getItem(slot)).entries())
                if (modifier.slotGroup.test(slot))
                    modifiers.put(attribute, modifier)

        customAttributesOf(entity).setGearModifiers(modifiers)
    }

    /** Drops the custom attributes of an entity that is gone. */
    fun forget(entity: Entity) {
        customAttributes.remove(entity.uniqueId)
    }

    private fun customAttributesOf(entity: LivingEntity) = customAttributes.getOrPut(entity.uniqueId) { CustomAttributes() }

    /** Looking at an entity after it was removed can bring its attributes back. */
    private fun forgetMissingEntities() {
        customAttributes.keys.removeIf { Bukkit.getPlayer(it) == null && Bukkit.getEntity(it) == null }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    @Suppress("unused")
    private fun onPlayerJoin(event: PlayerJoinEvent) = forget(event.player)

    @EventHandler(priority = EventPriority.MONITOR)
    @Suppress("unused")
    private fun onPlayerQuit(event: PlayerQuitEvent) = forget(event.player)

    /**
     * Adds an attribute modifier to this item. If the attribute is vanilla, use vanilla behavior. If the attribute is
     * custom, add the modifier to the modifier container on the item stack.
     * @param item The item to add a modifier to.
     * @param attribute The attribute to modify.
     * @param attributeModifier The modifier to add.
     */
    fun addAttributeModifier(item: ItemStack, attribute: AttributeWrapper, attributeModifier: AttributeModifier) {
        // If this is a vanilla attribute, do it the vanilla way.

        if (attribute.isVanilla && attribute.wrappedAttribute != null) {
            item.editMeta(Consumer { meta: ItemMeta? ->
                meta!!.removeAttributeModifier(attribute.wrappedAttribute!!, attributeModifier)
                meta.addAttributeModifier(attribute.wrappedAttribute!!, attributeModifier)
            })
            return
        }

        // If this is custom, retrieve the PDC that holds the attribute modifiers and add the attribute.
        item.editPersistentDataContainer { container: PersistentDataContainer ->
            val modifierContainer = container.getOrDefault(
                ATTRIBUTE_MODIFIERS_KEY,
                PersistentDataType.TAG_CONTAINER,
                container.adapterContext.newPersistentDataContainer()
            )
            val modifiersForAttribute =
                modifierContainer.getOrDefault(
                    attribute.key(),
                    CustomAttributeModifierCollection.ADAPTER,
                    CustomAttributeModifierCollection.empty()
                )
            modifiersForAttribute.addModifier(attributeModifier)
            modifierContainer.set(
                attribute.key(),
                CustomAttributeModifierCollection.ADAPTER,
                modifiersForAttribute
            )
            container.set(
                ATTRIBUTE_MODIFIERS_KEY,
                PersistentDataType.TAG_CONTAINER,
                modifierContainer
            )
        }
    }

    /**
     * Get all attribute modifiers for a specific attribute on an item.
     * @param item The item to query modifiers for.
     * @param wrapper The attribute to filter against.
     * @return A collection of attribute modifiers for the specific attribute.
     */
    fun getAttributeModifiers(item: ItemStack, wrapper: AttributeWrapper): MutableCollection<AttributeModifier?>? {
        // If this is a vanilla attribute, do it the vanilla way.

        if (wrapper.isVanilla && wrapper.wrappedAttribute != null)
            return item.itemMeta.getAttributeModifiers(wrapper.wrappedAttribute!!)

        // If this is custom, retrieve the PDC that holds the attribute modifiers and add the attribute.
        val container = item.persistentDataContainer

        // If this item has no attribute container, return null.
        val modifierContainer = container.get(ATTRIBUTE_MODIFIERS_KEY, PersistentDataType.TAG_CONTAINER)
        if (modifierContainer == null)
            return null

        // If this item has no modifiers for this attribute, return null.
        val modifierCollection = modifierContainer.get(wrapper.key(), CustomAttributeModifierCollection.ADAPTER)
        if (modifierCollection == null)
            return null

        return modifierCollection.modifiers
    }

    /**
     * Query all attribute modifiers of an item, no matter what the modifiers are for.
     * This will return vanilla AND custom attributes. Returns null if the item has no
     * attribute modifiers.
     * @param item The item to query attributes for.
     * @return A map that contains key value pairs for attributes and their modifiers.
     */
    fun getAttributeModifiers(item: ItemStack): Multimap<AttributeWrapper, AttributeModifier>? {

        val meta = item.itemMeta
        if (meta == null)
            return null

        // We need to find vanilla and custom attributes and put them together into a single map.
        // If the map ends up being empty, we will just return null to mimic vanilla behavior.
        val modifiers = HashMultimap.create<AttributeWrapper, AttributeModifier>()

        // Start with vanilla modifiers. This is pretty simple as we are just using vanilla behavior.
        if (meta.attributeModifiers != null) {
            for (vanillaModifier in meta.attributeModifiers!!.entries()) {
                val attribute = AttributeWrapper.fromAttribute(vanillaModifier.key)
                if (attribute == null) {
                    plugin.logger.warning("Unknown attribute " + vanillaModifier.key + ". Please add it to AttributeWrapper!")
                    continue
                }
                modifiers.put(attribute, vanillaModifier.value)
            }
        }

        modifiers.putAll(getCustomAttributeModifiers(item))
        return if (modifiers.isEmpty) null else modifiers
    }

    /** All modifiers of custom attributes on an item. */
    fun getCustomAttributeModifiers(item: ItemStack): Multimap<AttributeWrapper, AttributeModifier> {
        val modifiers = HashMultimap.create<AttributeWrapper, AttributeModifier>()
        if (item.isEmpty)
            return modifiers

        val container = item.persistentDataContainer.get(ATTRIBUTE_MODIFIERS_KEY, PersistentDataType.TAG_CONTAINER) ?: return modifiers
        for (key in container.keys) {
            val attribute = AttributeWrapper.fromKey(key) ?: continue
            val collection = container.get(key, CustomAttributeModifierCollection.ADAPTER) ?: continue
            modifiers.putAll(attribute, collection.modifiers)
        }
        return modifiers
    }

    /**
     * Removes attribute modifiers on this item that match the given key.
     * @param item The item to remove modifiers from.
     * @param namespacedKey The key to identify the attribute modifier.
     */
    fun removeAttributeModifiers(item: ItemStack, namespacedKey: NamespacedKey) {
        val meta = item.itemMeta
        if (meta == null)
            return

        // Remove vanilla attribute modifiers that match the key.
        if (meta.attributeModifiers != null)
            for (vanillaModifier in meta.attributeModifiers!!.entries())
                if (vanillaModifier.key.key == namespacedKey)
                    meta.removeAttributeModifier(vanillaModifier.key, vanillaModifier.value)

        item.setItemMeta(meta)

        // Remove custom attribute modifiers with a matching key.
        item.editPersistentDataContainer { container: PersistentDataContainer ->
            val modifierContainer = container.get(ATTRIBUTE_MODIFIERS_KEY, PersistentDataType.TAG_CONTAINER)
            if (modifierContainer == null)
                return@editPersistentDataContainer

            for (key in modifierContainer.keys) {
                val modifiers = modifierContainer.get(key, CustomAttributeModifierCollection.ADAPTER)
                if (modifiers == null)
                    continue

                // Remove a modifier from this container if it has it.
                modifiers.removeModifier(namespacedKey)
                modifierContainer.set(key, CustomAttributeModifierCollection.ADAPTER, modifiers)
            }
            container.set(ATTRIBUTE_MODIFIERS_KEY, PersistentDataType.TAG_CONTAINER, modifierContainer)
        }
    }

    /**
     * Completely wipe any modifier data from this item.
     * @param item The item to completely remove all modifier data from.
     */
    fun clearAttributeModifiers(item: ItemStack) {
        // All we need to do is remove the vanilla modifiers and clear the persistent data relating to modifiers.
        if (item.hasData(DataComponentTypes.ATTRIBUTE_MODIFIERS))
            item.setData(DataComponentTypes.ATTRIBUTE_MODIFIERS, ItemAttributeModifiers.itemAttributes().build())
        item.editPersistentDataContainer { container: PersistentDataContainer ->
            container.remove(ATTRIBUTE_MODIFIERS_KEY)
        }
    }

    companion object {
        private val FORGET_INTERVAL = TickTime.minutes(5)

        val ATTRIBUTE_MODIFIERS_KEY: NamespacedKey = NamespacedKey("smprpg", "custom_modifiers")

        @JvmStatic
        val instance: AttributeService
            get() = SMPRPG.getService(AttributeService::class.java)
    }
}
