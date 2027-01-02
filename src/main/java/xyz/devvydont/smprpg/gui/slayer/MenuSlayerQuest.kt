package xyz.devvydont.smprpg.gui.slayer

import io.papermc.paper.datacomponent.DataComponentTypes
import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.SMPRPG
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.services.SlayerService
import xyz.devvydont.smprpg.slayer.quest.SlayerClassification
import xyz.devvydont.smprpg.slayer.quest.SlayerType
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.formatting.MinecraftStringUtils
import xyz.devvydont.smprpg.util.formatting.Symbols
import xyz.devvydont.smprpg.util.formatting.TooltipStyle

/** Lets a player choose which tier of a slayer boss to fight. */
class MenuSlayerQuest(player: Player, private val type: SlayerType, parentMenu: MenuBase? = null) : MenuBase(player, ROWS, parentMenu) {

    init {
        this.sounds.setMenuClose(Sound.ENTITY_ENDER_DRAGON_HURT, 1f, 2f)
        setBorderFull()
        setBackButton(BACK_SLOT)
        SlayerClassification.entries.filter { it.slayerType == type }.forEachIndexed { index, tier ->
            setButton(FIRST_TIER_SLOT + index, createTierButton(tier, number = index + 1)) { confirmQuest(tier) }
        }
    }

    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        val background = when (type) {
            SlayerType.SHAMBLING_ABOMINATION -> Symbols.SLAYER_SHAMBLING_MENU
            SlayerType.PIGLIN_WARLORD -> Symbols.SLAYER_PIGLIN_MENU
            SlayerType.ILLAGER_WARLOCK -> Symbols.SLAYER_ILLAGER_MENU
        }
        event.titleOverride(
            ComponentUtils.merge(
                ComponentUtils.create(Symbols.OFFSET_NEG_1 + background, NamedTextColor.WHITE),
                ComponentUtils.create(
                    Symbols.OFFSET_NEG_128 + Symbols.OFFSET_NEG_32 + Symbols.OFFSET_NEG_2 + "Slayer",
                    Symbols.INVENTORY_TITLE_COLOR
                )
            )
        )
    }

    private fun confirmQuest(tier: SlayerClassification) {
        if (!SMPRPG.getService(SlayerService::class.java).canStartQuest(player, tier)) {
            player.playSound(player.location, Sound.ENTITY_VILLAGER_NO, 1f, 1f)
            return
        }

        openSubMenu(MenuSlayerQuestConfirmDialog(player, this, tier))
    }

    private fun createTierButton(tier: SlayerClassification, number: Int): ItemStack {
        val title = "${tier.entityType.Name} ${MinecraftStringUtils.numToRomanNumeral(number)}"
        val name = ComponentUtils.create(title, NamedTextColor.DARK_PURPLE, TextDecoration.BOLD)
        val description = buildList {
            add(ComponentUtils.create(DIFFICULTIES[number - 1], NamedTextColor.GRAY, TextDecoration.UNDERLINED))
            add(ComponentUtils.EMPTY)
            addAll(SlayerAbilityText.of(tier))
            add(ComponentUtils.EMPTY)
            if (tier !in TIERS_WITHOUT_INHERITANCE) {
                add(ComponentUtils.merge(name, ComponentUtils.create(" also inherits")))
                add(ComponentUtils.create("all abilities from previous boss tiers."))
                add(ComponentUtils.EMPTY)
            }
            add(ComponentUtils.merge(ComponentUtils.create("Cost: "), ComponentUtils.money(tier.cost)))
            add(ComponentUtils.merge(ComponentUtils.create("Exp Needed: "), numberOf(tier.xpToSpawn, NamedTextColor.AQUA)))
            add(
                ComponentUtils.merge(
                    ComponentUtils.create("Rewards: "),
                    numberOf(tier.slayerXpReward, NamedTextColor.LIGHT_PURPLE),
                    ComponentUtils.create(" Slayer Experience", NamedTextColor.LIGHT_PURPLE)
                )
            )
        }
        return SlayerIcons.of(type).also {
            it.editMeta { meta -> meta.displayName(name.decoration(TextDecoration.ITALIC, false)) }
            it.lore(ComponentUtils.cleanItalics(description))
            it.setData(DataComponentTypes.TOOLTIP_STYLE, TooltipStyle.INFO.key)
        }
    }

    private fun numberOf(amount: Int, color: NamedTextColor): Component = ComponentUtils.create("%,d".format(amount), color)

    private companion object {
        const val ROWS = 5
        const val FIRST_TIER_SLOT = 11
        const val BACK_SLOT = 40

        val DIFFICULTIES = listOf("Basic", "Intermediate", "Advanced", "Expert", "Brutal")

        /** The first tiers have nothing to inherit, and the second warlock's text already says what it keeps. */
        val TIERS_WITHOUT_INHERITANCE = setOf(
            SlayerClassification.SHAMBLING_HORROR_1,
            SlayerClassification.ILLAGER_WARLOCK_1,
            SlayerClassification.ILLAGER_WARLOCK_2,
        )
    }
}
