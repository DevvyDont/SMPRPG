package xyz.devvydont.smprpg.gui.player

import io.papermc.paper.datacomponent.DataComponentTypes
import net.kyori.adventure.text.format.NamedTextColor
import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.gui.InterfaceUtil.getNamedItemWithDescription
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.formatting.Symbols
import xyz.devvydont.smprpg.util.formatting.TooltipStyle

/** Explains attributes and their modifiers in the stats menus. */
object AttributeGuide {

    fun createItem(): ItemStack = getNamedItemWithDescription(
        Material.PAPER,
        ComponentUtils.create("Attribute Guide", NamedTextColor.AQUA),
        ComponentUtils.EMPTY,
        ComponentUtils.merge(
            ComponentUtils.create("Attributes", NamedTextColor.GOLD),
            ComponentUtils.create(" are the foundation of your")
        ),
        ComponentUtils.merge(
            ComponentUtils.create("character's "),
            ComponentUtils.create(Symbols.POWER + "power", NamedTextColor.YELLOW),
            ComponentUtils.create(". You can modify your")
        ),
        ComponentUtils.merge(
            ComponentUtils.create("attributes", NamedTextColor.GOLD),
            ComponentUtils.create(" in many ways, including but not limited to:")
        ),
        ComponentUtils.merge(
            ComponentUtils.create(Symbols.POINT + " Equipping "),
            ComponentUtils.create("armor", NamedTextColor.WHITE)
        ),
        ComponentUtils.merge(
            ComponentUtils.create(Symbols.POINT + " Holding "),
            ComponentUtils.create("tools/equipment", NamedTextColor.BLUE)
        ),
        ComponentUtils.merge(
            ComponentUtils.create(Symbols.POINT + " Leveling up "),
            ComponentUtils.create("skills", NamedTextColor.AQUA)
        ),
        ComponentUtils.merge(
            ComponentUtils.create(Symbols.POINT + " utilizing equipment "),
            ComponentUtils.create("reforges", NamedTextColor.GOLD)
        ),
        ComponentUtils.merge(
            ComponentUtils.create(Symbols.POINT + " augmenting equipment with "),
            ComponentUtils.create("enchantments", NamedTextColor.LIGHT_PURPLE)
        ),
        ComponentUtils.merge(
            ComponentUtils.create(Symbols.POINT + " Summoning "),
            ComponentUtils.create("pets", NamedTextColor.GREEN)
        ),
        ComponentUtils.EMPTY,
        ComponentUtils.merge(
            ComponentUtils.create("The individual effects that "),
            ComponentUtils.create("attributes", NamedTextColor.GOLD),
            ComponentUtils.create(" provide can")
        ),
        ComponentUtils.merge(ComponentUtils.create("be found when hovering over items in your inventory.")),
        ComponentUtils.merge(
            ComponentUtils.create("The way that attribute "),
            ComponentUtils.create("modifiers", NamedTextColor.AQUA),
            ComponentUtils.create(" display and apply")
        ),
        ComponentUtils.merge(
            ComponentUtils.create("can appear misleading and/or confusing due to the nature of how "),
            ComponentUtils.create("modifiers", NamedTextColor.AQUA)
        ),
        ComponentUtils.merge(
            ComponentUtils.create("work. "),
            ComponentUtils.create("There are 3 types of modifiers that are applied in the following order:")
        ),
        ComponentUtils.merge(
            ComponentUtils.create(
                Symbols.RIGHT_ARROW + " Additive:",
                NamedTextColor.GREEN
            ),
            ComponentUtils.create(" adds to your "),
            ComponentUtils.create("base value", NamedTextColor.BLUE),
            ComponentUtils.create(" (ex. +15)", NamedTextColor.DARK_GRAY)
        ),
        ComponentUtils.merge(
            ComponentUtils.create(Symbols.RIGHT_ARROW + " Scalar:", NamedTextColor.GREEN),
            ComponentUtils.create(" applies a single additive multiplier to base value + additive modifiers"),
            ComponentUtils.create(" (ex. +25%)", NamedTextColor.DARK_GRAY)
        ),
        ComponentUtils.merge(
            ComponentUtils.create(
                Symbols.RIGHT_ARROW + " Multiplicative:",
                NamedTextColor.GREEN
            ),
            ComponentUtils.create(" multiplies the final value after all other modifiers"),
            ComponentUtils.create(" (ex. x2)", NamedTextColor.DARK_GRAY)
        ),
        ComponentUtils.EMPTY,
        ComponentUtils.merge(
            ComponentUtils.create("The most important distinction is that "),
            ComponentUtils.create("scalar modifiers", NamedTextColor.GREEN),
            ComponentUtils.create(" stack "),
            ComponentUtils.create("additively", NamedTextColor.GREEN)
        ),
        ComponentUtils.merge(
            ComponentUtils.create("while "),
            ComponentUtils.create("multiplicative modifiers", NamedTextColor.GREEN),
            ComponentUtils.create(" stack "),
            ComponentUtils.create("multiplicatively!", NamedTextColor.LIGHT_PURPLE)
        ),
        ComponentUtils.EMPTY,
        ComponentUtils.create(
            "For example, if all 4 of your armor pieces have '+25% scalar modifiers'",
            NamedTextColor.DARK_GRAY
        ),
        ComponentUtils.create(
            "then you will have a net +100% (or x2) of that specific attribute!",
            NamedTextColor.DARK_GRAY
        ),
        ComponentUtils.create(
            "If they were instead '+25% multiplicative modifiers', you would then",
            NamedTextColor.DARK_GRAY
        ),
        ComponentUtils.create(
            "net an increase by about +144% (or ~2.44x) instead.",
            NamedTextColor.DARK_GRAY
        ),
        ComponentUtils.create(
            "The mathematical difference is due to the nature of what results from:",
            NamedTextColor.DARK_GRAY
        ),
        ComponentUtils.create(
            "value * (1 + .25 + .25 + ...)) vs. (value * 1.25 * 1.25 * ...)",
            NamedTextColor.DARK_GRAY
        )
    ).also { it.setData(DataComponentTypes.TOOLTIP_STYLE, TooltipStyle.INFO.key) }
}
