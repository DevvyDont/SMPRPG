package xyz.devvydont.smprpg

import org.bukkit.NamespacedKey
import org.bukkit.attribute.AttributeModifier
import org.bukkit.attribute.AttributeModifier.Operation
import org.junit.jupiter.api.Test
import xyz.devvydont.smprpg.attribute.CustomAttribute
import kotlin.test.assertEquals

class CustomAttributeTest {

    private val attribute = CustomAttribute().apply { baseValue = 100.0 }

    @Test
    fun `flat bonuses come first, then added percentages, then multipliers`() {
        attribute.addModifier(modifier("flat", 100.0, Operation.ADD_NUMBER))
        attribute.addModifier(modifier("quarter", 0.25, Operation.ADD_SCALAR))
        attribute.addModifier(modifier("another_quarter", 0.25, Operation.ADD_SCALAR))
        attribute.addModifier(modifier("double", 1.0, Operation.MULTIPLY_SCALAR_1))
        attribute.addModifier(modifier("double_again", 1.0, Operation.MULTIPLY_SCALAR_1))
        assertEquals(200.0 * 1.5 * 2 * 2, attribute.value)
    }

    @Test
    fun `a modifier replaces the one with the same key`() {
        attribute.addModifier(modifier("bonus", 10.0, Operation.ADD_NUMBER))
        attribute.addModifier(modifier("bonus", 20.0, Operation.ADD_NUMBER))
        assertEquals(120.0, attribute.value)
        attribute.removeModifier(NamespacedKey("test", "bonus"))
        assertEquals(100.0, attribute.value)
    }

    private fun modifier(name: String, amount: Double, operation: Operation) = AttributeModifier(NamespacedKey("test", name), amount, operation)
}
