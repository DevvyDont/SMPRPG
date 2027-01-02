package xyz.devvydont.smprpg.items.data

import net.kyori.adventure.key.InvalidKeyException
import net.kyori.adventure.key.Key
import org.bukkit.Material
import org.bukkit.attribute.AttributeModifier
import org.bukkit.configuration.ConfigurationSection
import org.bukkit.configuration.InvalidConfigurationException
import org.bukkit.configuration.MemoryConfiguration
import org.bukkit.configuration.file.YamlConfiguration
import xyz.devvydont.smprpg.attribute.AttributeWrapper
import xyz.devvydont.smprpg.items.ItemClassification
import xyz.devvydont.smprpg.items.ItemRarity
import xyz.devvydont.smprpg.recipe.core.ItemIdentifier
import xyz.devvydont.smprpg.skills.SkillType

/** The valid items of one or more files, by id, and one line for everything that is wrong with the rest. */
class ParsedItems(val definitions: Map<String, ItemDefinition>, val problems: List<String>)

/**
 * Turns the text of an item file into definitions. An invalid item is reported and left out, without affecting the others in
 * its file. Fields with an unknown name are invalid too, because a typo would otherwise silently do nothing.
 */
object ItemFileParser {

    private const val DEFAULTS = "defaults"
    private const val ITEMS = "items"

    private const val NAME = "name"
    private const val TYPE = "type"
    private const val MATERIAL = "material"
    private const val RARITY = "rarity"
    private const val GLOW = "glow"
    private const val MODEL = "model"
    private const val WORN_MODEL = "worn_model"
    private const val POWER_RATING = "power_rating"
    private const val DURABILITY = "durability"
    private const val REPAIR_WITH = "repair_with"
    private const val REQUIREMENTS = "requirements"
    private const val STATS = "stats"
    private const val SPEAR = "spear"
    private val ITEM_FIELDS = setOf(
        NAME, TYPE, MATERIAL, RARITY, GLOW, MODEL, WORN_MODEL, POWER_RATING, DURABILITY, REPAIR_WITH, REQUIREMENTS, STATS, SPEAR
    )

    private const val DELAY = "delay"
    private const val DAMAGE_MULTIPLIER = "damage_multiplier"
    private const val DISMOUNT_TICKS = "dismount_ticks"
    private const val DISMOUNT_SPEED = "dismount_speed"
    private const val KNOCKBACK_TICKS = "knockback_ticks"
    private const val DAMAGE_TICKS = "damage_ticks"
    private val SPEAR_FIELDS = setOf(DELAY, DAMAGE_MULTIPLIER, DISMOUNT_TICKS, DISMOUNT_SPEED, KNOCKBACK_TICKS, DAMAGE_TICKS)

    /** How a stat changes the player's total, when it isn't simply added. */
    private val OPERATIONS = mapOf(
        "scale" to AttributeModifier.Operation.ADD_SCALAR,
        "multiply" to AttributeModifier.Operation.MULTIPLY_SCALAR_1,
    )

    /** Multiplying by 1 plus this leaves nothing of a stat, no matter what else the player has. */
    private const val REMOVES_EVERYTHING = -1.0

    /** @param files the text of each file, by the name to use for it in problems. */
    fun parse(files: Map<String, String>): ParsedItems {
        val definitions = LinkedHashMap<String, ItemDefinition>()
        val problems = mutableListOf<String>()
        for ((file, contents) in files)
            parseFile(file, contents, definitions, problems)
        return ParsedItems(definitions, problems)
    }

    private fun parseFile(
        file: String, contents: String, definitions: MutableMap<String, ItemDefinition>, problems: MutableList<String>
    ) {
        try {
            val yaml = YamlConfiguration()
            yaml.loadFromString(contents)
            rejectUnknown(yaml, setOf(DEFAULTS, ITEMS))

            val items = section(yaml, ITEMS)
            for (id in items.getKeys(false)) {
                try {
                    if (id in definitions)
                        throw InvalidItemException("another item has this id")
                    definitions[id] = parseItem(id, withDefaults(section(items, id), yaml.getConfigurationSection(DEFAULTS)))
                } catch (e: InvalidItemException) {
                    problems += "$id ($file): ${e.message}"
                }
            }
        } catch (e: InvalidItemException) {
            problems += "$file: ${e.message}"
        } catch (e: InvalidConfigurationException) {
            problems += "$file: not valid YAML: ${e.message}"
        }
    }

    private fun withDefaults(item: ConfigurationSection, defaults: ConfigurationSection?): ConfigurationSection {
        val merged = MemoryConfiguration()
        defaults?.getValues(false)?.forEach(merged::set)
        item.getValues(false).forEach(merged::set)
        return merged
    }

    private fun parseItem(id: String, item: ConfigurationSection): ItemDefinition {
        rejectUnknown(item, ITEM_FIELDS)
        val classification = enumValue<ItemClassification>(text(item, TYPE), TYPE)
        if (classification !in EquipmentComponents.ACTIVE_SLOTS)
            throw InvalidItemException("items of type '${item.getString(TYPE)}' can't be defined in a file yet")
        if ((classification == ItemClassification.SPEAR) != item.contains(SPEAR))
            throw InvalidItemException("'$SPEAR' is required for spears, and only allowed for them")

        return ItemDefinition(
            id = id,
            basics = ItemBasics(
                name = text(item, NAME),
                material = material(text(item, MATERIAL)),
                rarity = enumValue<ItemRarity>(text(item, RARITY), RARITY),
                glow = flag(item, GLOW),
            ),
            classification = classification,
            model = optionalKey(item, MODEL),
            wornModel = optionalKey(item, WORN_MODEL),
            powerRating = wholeNumber(item, POWER_RATING, 0),
            durability = wholeNumber(item, DURABILITY, 1),
            repairWith = identifiers(item, REPAIR_WITH),
            requirements = requirements(item),
            stats = stats(item),
            spear = if (item.contains(SPEAR)) spear(section(item, SPEAR)) else null,
        )
    }

    private fun requirements(item: ConfigurationSection): Map<SkillType, Int> {
        if (!item.contains(REQUIREMENTS))
            return emptyMap()

        val requirements = section(item, REQUIREMENTS)
        return requirements.getKeys(false).associate { skill -> enumValue<SkillType>(skill, "skill") to wholeNumber(requirements, skill, 0) }
    }

    private fun stats(item: ConfigurationSection): List<ItemStat> {
        val stats = section(item, STATS)
        return stats.getKeys(false).map { name ->
            val stat = stat(stats, name)
            if (stat.amount == 0.0)
                throw InvalidItemException("'$name' does nothing, because it is 0")
            if (stat.operation == AttributeModifier.Operation.MULTIPLY_SCALAR_1 && stat.amount <= REMOVES_EVERYTHING)
                throw InvalidItemException("'$name' would always be 0 in total, because it is multiplied by ${stat.amount}")
            stat
        }
    }

    private fun stat(stats: ConfigurationSection, name: String): ItemStat {
        val attribute = enumValue<AttributeWrapper>(name, "stat")
        if (!stats.isConfigurationSection(name))
            return ItemStat(attribute, number(stats, name), AttributeModifier.Operation.ADD_NUMBER)

        val change = section(stats, name)
        val operationName = change.getKeys(false).singleOrNull()
        val operation = OPERATIONS[operationName]
        if (operationName == null || operation == null)
            throw InvalidItemException("'$name' must be a number or have one of: ${OPERATIONS.keys.joinToString()}")
        return ItemStat(attribute, number(change, operationName), operation)
    }

    private fun spear(spear: ConfigurationSection): SpearDefinition {
        rejectUnknown(spear, SPEAR_FIELDS)
        return SpearDefinition(
            delay = wholeNumber(spear, DELAY, 0),
            damageMultiplier = number(spear, DAMAGE_MULTIPLIER).toFloat(),
            dismountTicks = wholeNumber(spear, DISMOUNT_TICKS, 0),
            dismountSpeed = number(spear, DISMOUNT_SPEED).toFloat(),
            knockbackTicks = wholeNumber(spear, KNOCKBACK_TICKS, 0),
            damageTicks = wholeNumber(spear, DAMAGE_TICKS, 0),
        )
    }

    private fun rejectUnknown(section: ConfigurationSection, known: Set<String>) {
        val unknown = section.getKeys(false) - known
        if (unknown.isNotEmpty())
            throw InvalidItemException("unknown field: ${unknown.joinToString()}")
    }

    private fun section(parent: ConfigurationSection, field: String): ConfigurationSection =
        parent.getConfigurationSection(field) ?: throw InvalidItemException("'$field' is missing or has no fields")

    private fun text(section: ConfigurationSection, field: String): String =
        section.getString(field) ?: throw InvalidItemException("'$field' is missing")

    private fun flag(section: ConfigurationSection, field: String): Boolean {
        if (section.contains(field) && !section.isBoolean(field))
            throw InvalidItemException("'$field' must be true or false")
        return section.getBoolean(field)
    }

    private fun number(section: ConfigurationSection, field: String): Double {
        val number = (section.get(field) as? Number)?.toDouble()
        if (number == null || !number.isFinite())
            throw InvalidItemException("'$field' must be a number")
        return number
    }

    private fun wholeNumber(section: ConfigurationSection, field: String, minimum: Int): Int {
        if (!section.isInt(field) || section.getInt(field) < minimum)
            throw InvalidItemException("'$field' must be a whole number of at least $minimum")
        return section.getInt(field)
    }

    /** One item id, or a list of them. */
    private fun identifiers(section: ConfigurationSection, field: String): List<ItemIdentifier> {
        if (section.isList(field))
            return section.getStringList(field).map(ItemIdentifier::parse)
        return listOf(ItemIdentifier.parse(text(section, field)))
    }

    private fun optionalKey(section: ConfigurationSection, field: String): Key? {
        val key = section.getString(field) ?: return null
        try {
            return Key.key(key)
        } catch (e: InvalidKeyException) {
            throw InvalidItemException("'$field' is not a valid key: ${e.message}")
        }
    }

    private fun material(name: String): Material {
        val material = Material.matchMaterial(name)
        if (material == null || !material.isItem || material.isAir)
            throw InvalidItemException("there is no item material '$name'")
        return material
    }

    private inline fun <reified T : Enum<T>> enumValue(name: String, what: String): T =
        enumValues<T>().firstOrNull { it.name.equals(name, ignoreCase = true) }
            ?: throw InvalidItemException("there is no $what '$name'")

    private class InvalidItemException(message: String) : Exception(message)
}
