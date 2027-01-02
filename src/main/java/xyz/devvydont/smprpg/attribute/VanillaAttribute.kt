package xyz.devvydont.smprpg.attribute

import org.bukkit.NamespacedKey
import org.bukkit.attribute.AttributeInstance
import org.bukkit.attribute.AttributeModifier

/** An attribute that Minecraft applies and saves by itself. */
class VanillaAttribute(private val instance: AttributeInstance) : LiveAttribute {

    override var baseValue: Double by instance::baseValue

    override val value: Double get() = instance.value

    override val modifiers: Collection<AttributeModifier> get() = instance.modifiers

    override fun addModifier(modifier: AttributeModifier) {
        // Minecraft refuses a modifier if its key is already in use.
        instance.removeModifier(modifier.key())
        instance.addModifier(modifier)
    }

    override fun removeModifier(key: NamespacedKey) = instance.removeModifier(key)

    override fun clearModifiers() = instance.modifiers.toList().forEach(instance::removeModifier)
}
