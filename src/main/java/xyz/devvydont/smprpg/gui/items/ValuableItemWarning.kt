package xyz.devvydont.smprpg.gui.items

import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Sound
import org.bukkit.entity.Player
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.util.formatting.ComponentUtils

/** Stops players from shift-clicking gear they worked on into menus that destroy it. */
object ValuableItemWarning {

    /**
     * Warns the player if an item is enchanted or reforged.
     * @param action What the menu does with the item, such as "sell".
     * @return True if the player was warned.
     */
    fun warn(player: Player, item: ItemStack, action: String): Boolean {
        val isValuable = item.enchantments.isNotEmpty() || ItemService.blueprint(item).isReforged(item)
        if (!isValuable)
            return false

        val error = ComponentUtils.merge(
            ComponentUtils.create("WHOA THERE!", NamedTextColor.RED, TextDecoration.BOLD),
            ComponentUtils.create(" Do you really want to $action this? Manually drag the item in the menu if so.")
        )
        player.sendMessage(ComponentUtils.alert(error, NamedTextColor.RED))
        player.playSound(player.location, Sound.ENTITY_VILLAGER_DEATH, 1f, 1.5f)
        return true
    }
}
