package xyz.devvydont.smprpg.attribute

import com.google.common.collect.Multimap
import org.bukkit.NamespacedKey
import org.bukkit.attribute.AttributeModifier
import java.util.EnumMap

/** The custom attributes of one entity. */
class CustomAttributes {

    private val attributes = EnumMap<AttributeWrapper, CustomAttribute>(AttributeWrapper::class.java)
    private var gearModifiers = emptyList<Pair<AttributeWrapper, NamespacedKey>>()

    fun get(attribute: AttributeWrapper): CustomAttribute? = attributes[attribute]

    fun getOrCreate(attribute: AttributeWrapper): CustomAttribute = attributes.getOrPut(attribute) { CustomAttribute() }

    /** Swaps the modifiers of the last known gear for those of the current gear. */
    fun setGearModifiers(modifiers: Multimap<AttributeWrapper, AttributeModifier>) {
        for ((attribute, key) in gearModifiers)
            get(attribute)?.removeModifier(key)

        for ((attribute, modifier) in modifiers.entries())
            getOrCreate(attribute).addModifier(modifier)

        gearModifiers = modifiers.entries().map { (attribute, modifier) -> attribute to modifier.key }
    }
}
