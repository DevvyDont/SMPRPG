package xyz.devvydont.smprpg

import xyz.devvydont.smprpg.gui.base.Pager
import kotlin.test.Test
import kotlin.test.assertEquals

class PagerTest {

    private val pager = Pager(3)

    @Test
    fun `a list that exactly fills its pages has no empty page`() {
        assertEquals(listOf(1, 2, 3), pager.pageOf((1..6).toList()))
        assertEquals(2, pager.count)
    }

    @Test
    fun `the last page can be shorter`() {
        pager.pageOf((1..7).toList())
        pager.turn(2)
        assertEquals(listOf(7), pager.pageOf((1..7).toList()))
    }

    @Test
    fun `pages wrap around at both ends`() {
        pager.setTotal(7)
        pager.turn(-1)
        assertEquals(2, pager.index)
        pager.turn(1)
        assertEquals(0, pager.index)
    }

    @Test
    fun `a list that gets shorter shows its new last page`() {
        pager.setTotal(9)
        pager.turn(2)
        assertEquals(listOf(4), pager.pageOf((1..4).toList()))
    }

    @Test
    fun `an empty list has one empty page`() {
        assertEquals(emptyList(), pager.pageOf(emptyList<Int>()))
        pager.turn(1)
        assertEquals(0, pager.index)
        assertEquals(1, pager.count)
    }
}
