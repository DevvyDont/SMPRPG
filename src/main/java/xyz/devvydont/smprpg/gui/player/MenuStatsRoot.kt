package xyz.devvydont.smprpg.gui.player

import net.kyori.adventure.text.Component
import net.kyori.adventure.text.format.NamedTextColor
import net.kyori.adventure.text.format.TextDecoration
import org.bukkit.Material
import org.bukkit.entity.Player
import org.bukkit.event.inventory.InventoryClickEvent
import org.bukkit.event.inventory.InventoryOpenEvent
import org.bukkit.inventory.ItemStack
import org.bukkit.inventory.meta.ItemMeta
import xyz.devvydont.smprpg.attribute.AttributeCategory
import xyz.devvydont.smprpg.gui.base.MenuBase
import xyz.devvydont.smprpg.items.CustomItemType
import xyz.devvydont.smprpg.services.ItemService
import xyz.devvydont.smprpg.snapshot.EntitySnapshot
import xyz.devvydont.smprpg.util.formatting.ComponentUtils
import xyz.devvydont.smprpg.util.formatting.Symbols
import java.text.DecimalFormat
import java.util.function.Consumer

class MenuStatsRoot(player: Player, private val target: EntitySnapshot, parentMenu: MenuBase?) :
    MenuBase(player, 3, parentMenu) {
    private val df = DecimalFormat("#.##")

    init {
        render()
    }

    fun render() {
        this.setBorderBottom()
        this.setBackButton(22)

        var index = 10
        for (category in AttributeCategory.entries) {
            this.setButton(
                index,
                generateItemDisplay(category)
            ) { _: InventoryClickEvent -> handleClick(category) }
            index++
        }

        this.setSlot(4, AttributeGuide.createItem())
    }

    private fun generateItemDisplay(category: AttributeCategory): ItemStack {
        val item = when (category) {
            AttributeCategory.COMBAT -> ItemService.generate(Material.IRON_SWORD)
            AttributeCategory.SURVIVABILITY -> ItemService.generate(Material.SHIELD)
            AttributeCategory.MOVEMENT -> ItemService.generate(Material.LEATHER_BOOTS)
            AttributeCategory.FORAGING -> ItemService.generate(Material.IRON_PICKAXE)
            AttributeCategory.FISHING -> ItemService.generate(CustomItemType.IRON_ROD)
            AttributeCategory.PROFICIENCY -> ItemService.generate(Material.EXPERIENCE_BOTTLE)
            AttributeCategory.SPECIAL -> ItemService.generate(Material.NETHER_STAR)
        }

        item.editMeta(Consumer editMeta@{ meta: ItemMeta ->
            val displayName = ComponentUtils.create(category.DisplayName, NamedTextColor.GOLD)
            meta.displayName(displayName.decoration(TextDecoration.ITALIC, false))
            val lore = ArrayList<Component?>()
            lore.add(ComponentUtils.create(category.Description))
            lore.add(ComponentUtils.EMPTY)

            for ((attribute, stat) in target.stats.filterKeys { it.Category == category })
                lore.add(
                    ComponentUtils.merge(
                        ComponentUtils.create("${attribute.DisplayName}: "),
                        ComponentUtils.create(df.format(stat.value), NamedTextColor.GREEN)
                    )
                )
            meta.lore(ComponentUtils.cleanItalics(lore))
        })

        return item
    }

    private fun handleClick(category: AttributeCategory) {
        openSubMenu(SubmenuStatOverview(player, target, category, this))
    }

    override fun handleInventoryOpened(event: InventoryOpenEvent) {
        event.titleOverride(ComponentUtils.merge(
            ComponentUtils.create(Symbols.OFFSET_NEG_1 + Symbols.STAT_MAIN_MENU, NamedTextColor.WHITE),
            ComponentUtils.create(
                Symbols.OVERLAY_BG_OFFSET_STANDARD + "Statistics",
                Symbols.INVENTORY_TITLE_COLOR
            )
        ))
    }
}
