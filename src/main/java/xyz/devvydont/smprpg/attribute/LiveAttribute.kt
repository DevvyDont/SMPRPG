package xyz.devvydont.smprpg.attribute

import org.bukkit.NamespacedKey
import org.bukkit.attribute.AttributeModifier

/** One attribute of one entity. Changes take effect immediately, for vanilla and custom attributes alike. */
interface LiveAttribute {

    var baseValue: Double

    /** The base value with every modifier applied. */
    val value: Double

    val modifiers: Collection<AttributeModifier>

    /** Adds a modifier, and replaces any other with the same key. */
    fun addModifier(modifier: AttributeModifier)

    fun removeModifier(key: NamespacedKey)

    fun clearModifiers()
}
