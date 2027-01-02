package xyz.devvydont.smprpg.attribute

import org.bukkit.NamespacedKey
import org.bukkit.attribute.AttributeModifier

/** An attribute that Minecraft doesn't know about. It follows the same math as the vanilla ones. */
class CustomAttribute : LiveAttribute {

    private val modifiersByKey = HashMap<NamespacedKey, AttributeModifier>()

    override var baseValue = 0.0

    override val value: Double
        get() {
            var sum = baseValue
            var scalar = 1.0
            var multiplier = 1.0
            for (modifier in modifiersByKey.values) {
                when (modifier.operation) {
                    AttributeModifier.Operation.ADD_NUMBER -> sum += modifier.amount
                    AttributeModifier.Operation.ADD_SCALAR -> scalar += modifier.amount
                    AttributeModifier.Operation.MULTIPLY_SCALAR_1 -> multiplier *= 1 + modifier.amount
                }
            }
            return sum * scalar * multiplier
        }

    override val modifiers: Collection<AttributeModifier>
        get() = modifiersByKey.values.toList()

    override fun addModifier(modifier: AttributeModifier) {
        modifiersByKey[modifier.key] = modifier
    }

    override fun removeModifier(key: NamespacedKey) {
        modifiersByKey.remove(key)
    }

    override fun clearModifiers() = modifiersByKey.clear()
}
