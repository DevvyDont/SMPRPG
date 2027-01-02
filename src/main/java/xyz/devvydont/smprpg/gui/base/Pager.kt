package xyz.devvydont.smprpg.gui.base

/** Splits a list into pages and remembers which page is showing. Going past either end wraps around. */
class Pager(val pageSize: Int) {

    /** The page that is showing, starting at 0. */
    var index = 0
        private set

    /** How many pages there are. An empty list still has one. */
    var count = 1
        private set

    init {
        require(pageSize > 0) { "A page must fit at least one item" }
    }

    /** Updates the number of pages. If the list got too short for the page that was showing, this moves to the last one. */
    fun setTotal(total: Int) {
        count = Math.ceilDiv(total, pageSize).coerceAtLeast(1)
        index = index.coerceAtMost(count - 1)
    }

    /** Updates the number of pages and returns the items on the page that is showing. */
    fun <T> pageOf(items: List<T>): List<T> {
        setTotal(items.size)
        return items.drop(index * pageSize).take(pageSize)
    }

    fun turn(pages: Int) {
        index = Math.floorMod(index + pages, count)
    }

    /** Goes back to the first page, such as when a filter changes. */
    fun reset() {
        index = 0
    }
}
