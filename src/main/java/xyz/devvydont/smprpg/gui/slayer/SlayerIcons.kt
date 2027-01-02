package xyz.devvydont.smprpg.gui.slayer

import org.bukkit.Material
import org.bukkit.inventory.ItemStack
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.slayer.quest.SlayerType

/** The item that stands for each slayer boss in menus. */
object SlayerIcons {

    fun of(type: SlayerType): ItemStack = when (type) {
        SlayerType.SHAMBLING_ABOMINATION -> ItemService.generate(CustomItemType.NECROTIC_FLESH)
        SlayerType.PIGLIN_WARLORD -> ItemService.generate(Material.COOKED_PORKCHOP)
        SlayerType.ILLAGER_WARLOCK -> ItemService.generate(CustomItemType.SPELL_POWDER)
    }
}
