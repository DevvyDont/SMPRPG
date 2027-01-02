package xyz.devvydont.smprpg.gui.slayer

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextColor
import net.kyori.adventure.text.format.TextDecoration
import xyz.devvydont.smprpg.slayer.quest.SlayerClassification
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

/** Describes the abilities that each slayer boss gains over the tier before it. */
object SlayerAbilityText {

    fun of(tier: SlayerClassification): List<Component> = when (tier) {
        SlayerClassification.SHAMBLING_HORROR_1 -> listOf(
            ComponentUtils.create("Not-so-shambling Gait", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.create("The Shambling Abomination will"),
            ComponentUtils.create("chase you down at a relatively"),
            ComponentUtils.create("quick pace, and strike when close."),
        )

        SlayerClassification.SHAMBLING_HORROR_2 -> listOf(
            ComponentUtils.create("Ferocious Frenzy", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.create("The Shambling Abomination will"),
            ComponentUtils.create("drastically speed up at half health,"),
            ComponentUtils.merge(
                ComponentUtils.create("and "),
                ComponentUtils.create("double", NamedTextColor.RED),
                ComponentUtils.create(" its attack rate."),
            ),
        )

        SlayerClassification.SHAMBLING_HORROR_3 -> listOf(
            ComponentUtils.create("Furious Frenzy", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("The "),
                ComponentUtils.create("Ferocious Frenzy", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
                ComponentUtils.create(" ability now also grants"),
            ),
            ComponentUtils.merge(
                ComponentUtils.create("a "),
                ComponentUtils.create("50%", NamedTextColor.RED),
                ComponentUtils.create(" increase in strength when activated."),
            ),
        )

        SlayerClassification.SHAMBLING_HORROR_4 -> listOf(
            ComponentUtils.create("Spontaneous Human(?) Combustion", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("The "),
                ComponentUtils.create("Shambling Horror", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD),
                ComponentUtils.create(" will implode every"),
            ),
            ComponentUtils.merge(
                ComponentUtils.create("10 seconds", NamedTextColor.RED),
                ComponentUtils.create(", dealing "),
                ComponentUtils.create("500", NamedTextColor.RED),
                ComponentUtils.create(" true damage to players "),
            ),
            ComponentUtils.create("that are caught in range."),
        )

        SlayerClassification.SHAMBLING_HORROR_5 -> listOf(
            ComponentUtils.create("Syphon", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("The "),
                ComponentUtils.create("Shambling Abomination", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD),
                ComponentUtils.create(" will syphon "),
                ComponentUtils.create("10%", NamedTextColor.RED),
                ComponentUtils.create(" of your max health every 3")),
            ComponentUtils.merge(
                ComponentUtils.create("seconds, and return "),
                ComponentUtils.create("1000x", NamedTextColor.RED),
                ComponentUtils.create(" the syphoned amount as healing to itself."),
            ),
            ComponentUtils.EMPTY,
            ComponentUtils.create("Ragnarok Rage", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("Furious Frenzy", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
                ComponentUtils.create(" now triggers at "),
                ComponentUtils.create("35%", NamedTextColor.RED),
                ComponentUtils.create(" health,"),
            ),
            ComponentUtils.merge(
                ComponentUtils.create("quickens", NamedTextColor.RED),
                ComponentUtils.create(" the rate that "),
                ComponentUtils.create("Spontaneous Human(?) Combustion", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED)),
            ComponentUtils.merge(
                ComponentUtils.create("triggers by"),
                ComponentUtils.create(" 2x", NamedTextColor.RED),
                ComponentUtils.create(", and increases the true damage dealt to "),
                ComponentUtils.create("1000", NamedTextColor.RED),
                ComponentUtils.create(".")
            ),
        )

        SlayerClassification.ILLAGER_WARLOCK_1 -> listOf(
            ComponentUtils.create("Spellbook", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("The "),
                ComponentUtils.create("Illager Warlock", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD),
                ComponentUtils.create(" uses their")
            ),
            ComponentUtils.merge(
                ComponentUtils.create("spellbook to cast "),
                ComponentUtils.create("Teleport", NamedTextColor.LIGHT_PURPLE),
                ComponentUtils.create(" and "),
                ComponentUtils.create("Fireball", NamedTextColor.RED),
                ComponentUtils.create(".")
            ),
            ComponentUtils.EMPTY,
            ComponentUtils.create("Postmortal", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("The "),
                ComponentUtils.create("Illager Warlock", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD),
                ComponentUtils.create(" will use their")
            ),
            ComponentUtils.merge(
                ComponentUtils.create("Totem of Undying", NamedTextColor.BLUE),
                ComponentUtils.create(" and revive on first death.")
            ),
        )

        SlayerClassification.ILLAGER_WARLOCK_2 -> listOf(
            ComponentUtils.create("Spellbook", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("The "),
                ComponentUtils.create("Illager Warlock", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD),
                ComponentUtils.create(" expands their")
            ),
            ComponentUtils.merge(
                ComponentUtils.create("spellbook to include "),
                ComponentUtils.create("Fangs", TextColor.color(252, 240, 194)),
                ComponentUtils.create(".")
            ),
            ComponentUtils.EMPTY,
            ComponentUtils.create("Arcane Aura", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("The "),
                ComponentUtils.create("Illager Warlock", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD),
                ComponentUtils.create(" summons an arcane field around")
            ),
            ComponentUtils.merge(
                ComponentUtils.create("them that "),
                ComponentUtils.create("damages", NamedTextColor.RED),
                ComponentUtils.create(", "),
                ComponentUtils.create("drains mana", NamedTextColor.AQUA),
                ComponentUtils.create(", or"),
                ComponentUtils.create(" slows players", NamedTextColor.YELLOW),
            ),
            ComponentUtils.create("depending on the aura color."),
        )

        SlayerClassification.ILLAGER_WARLOCK_3 -> listOf(
            ComponentUtils.create("Spellbook", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("The "),
                ComponentUtils.create("Illager Warlock", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD),
                ComponentUtils.create(" expands their")
            ),
            ComponentUtils.merge(
                ComponentUtils.create("spellbook to include "),
                ComponentUtils.create("Repel", NamedTextColor.BLUE),
                ComponentUtils.create(" and "),
                ComponentUtils.create("Rapid Snap", NamedTextColor.DARK_AQUA),
                ComponentUtils.create("."),
            ),
        )

        SlayerClassification.ILLAGER_WARLOCK_4 -> listOf(
            ComponentUtils.create("Spellbook", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("The "),
                ComponentUtils.create("Illager Warlock", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD),
                ComponentUtils.create(" expands their spellbook")
            ),
            ComponentUtils.merge(
                ComponentUtils.create("to include "),
                ComponentUtils.create("Summon Vex", TextColor.color(181, 209, 237)),
                ComponentUtils.create(" and improves "),
                ComponentUtils.create("Rapid Snap", NamedTextColor.DARK_AQUA),
                ComponentUtils.create("."),
            ),
        )

        SlayerClassification.ILLAGER_WARLOCK_5 -> listOf(
            ComponentUtils.create("Arcane Mastery", NamedTextColor.DARK_RED, TextDecoration.UNDERLINED),
            ComponentUtils.merge(
                ComponentUtils.create("The "),
                ComponentUtils.create("Illager Warlock", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD),
                ComponentUtils.create(" casts their spells")
            ),
            ComponentUtils.merge(
                ComponentUtils.create("significantly faster", NamedTextColor.AQUA),
                ComponentUtils.create(" than previous tiers."),
            ),
        )
    }
}
