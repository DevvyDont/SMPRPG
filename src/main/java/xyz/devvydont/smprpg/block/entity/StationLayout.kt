package xyz.devvydont.smprpg.block.entity

/**
 * Where everything is in the menu of a station block.
 *
 * @property ingredientSlots Filled by hoppers above the station.
 * @property extraSlot What the station needs besides ingredients, such as fuel. Filled by hoppers at its sides.
 * @property outputSlot Emptied by hoppers below the station. Players can't put anything in.
 * @property indicatorSlot Shows whether the station is running.
 * @property arrowSlot Shows the progress of the recipe.
 */
class StationLayout(
    val size: Int,
    val ingredientSlots: List<Int>,
    val extraSlot: Int,
    val outputSlot: Int,
    val indicatorSlot: Int,
    val indicatorModel: String,
    val arrowSlot: Int,
    val arrowModel: String,
) {
    val itemSlots: List<Int> = ingredientSlots + extraSlot + outputSlot
}
