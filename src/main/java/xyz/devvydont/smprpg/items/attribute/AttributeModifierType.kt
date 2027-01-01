package xyz.devvydont.smprpg.items.attribute

import org.bukkit.NamespacedKey
import java.util.*

enum class AttributeModifierType {
    BASE,
    ENCHANTMENT,
    REFORGE,
    AUGMENT
    ;

    val Key: NamespacedKey = NamespacedKey("smprpg", "modifier-" + name.lowercase(Locale.getDefault()))

    fun keyForItem(item: String?): NamespacedKey {
        return NamespacedKey(Key.getNamespace(), item + "_" + name.lowercase(Locale.getDefault()))
    }

    /**
     * A key for one of several sources of the same type on an item, such as one of its enchantments. Modifiers of an
     * attribute that share a key replace each other instead of adding up.
     */
    fun keyForItem(item: String?, source: String): NamespacedKey {
        return NamespacedKey(Key.getNamespace(), keyForItem(item).value() + "_" + source)
    }
}
