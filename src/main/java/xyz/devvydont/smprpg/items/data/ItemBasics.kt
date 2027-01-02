package xyz.devvydont.smprpg.items.data

import org.bukkit.Material
import xyz.devvydont.smprpg.items.ItemRarity

/** What every custom item has, whether it is defined in code or in a file. */
data class ItemBasics(val name: String, val material: Material, val rarity: ItemRarity, val glow: Boolean)
