package boolgasoft.funcboard

import kotlin.test.Test
import kotlin.test.assertEquals

class VariantGridTest {

    /** Cells of 100 x 120, from (50, 200); the key is right below them, 120 high. */
    private fun grid(count: Int, columns: Int, home: Int = 0): VariantGrid {
        val lRows = (count + columns - 1) / columns
        return VariantGrid(count, columns, 50f, 200f, 100f, 120f, 200f + (lRows + 1) * 120f, home)
    }

    @Test
    fun theColumnAboveTheFinger() {
        val lGrid = grid(4, 4)
        // on the variants, then on the key below them
        for (lY in listOf(260f, 380f)) {
            assertEquals(0, lGrid.at(60f, lY))
            assertEquals(0, lGrid.at(149f, lY))
            assertEquals(1, lGrid.at(151f, lY))
            assertEquals(3, lGrid.at(440f, lY))
        }
    }

    @Test
    fun pastAnEdgeTheLastOne() {
        val lGrid = grid(4, 4)
        assertEquals(0, lGrid.at(-300f, 300f))
        assertEquals(3, lGrid.at(2_000f, 300f))
        assertEquals(2, lGrid.at(260f, -500f))
    }

    @Test
    fun underTheKeyNothing() {
        val lGrid = grid(4, 4)
        assertEquals(1, lGrid.at(160f, 440f))
        assertEquals(VariantGrid.NONE, lGrid.at(160f, 441f))
    }

    @Test
    fun theLowestRowFirst() {
        // 3 rows: 0..7 from y 440 to 560, 8..15 above, 16 and 17 at the top
        val lGrid = grid(18, 8)
        assertEquals(1, lGrid.at(160f, 600f))
        assertEquals(1, lGrid.at(160f, 441f))
        assertEquals(9, lGrid.at(160f, 439f))
        assertEquals(17, lGrid.at(160f, 210f))
        // the top row is shorter
        assertEquals(17, lGrid.at(700f, 210f))
    }

    @Test
    fun aCellContainsItsOwnVariant() {
        for (lHome in 0 until 8) {
            val lGrid = grid(18, 8, lHome)
            // the middle of each cell, from the lowest row, whose top is at 440
            for (lCell in 0 until 18) {
                assertEquals(lGrid.variantIn(lCell), lGrid.at(50f + lCell % 8 * 100f + 50f, 440f - lCell / 8 * 120f + 60f))
            }
            assertEquals((0 until 18).toSet(), (0 until 18).map { lGrid.variantIn(it) }.toSet())
        }
    }

    @Test
    fun theFirstVariantAboveTheKey() {
        // the next ones on its right, then on its left, the closest first
        assertEquals(listOf(4, 3, 0, 1, 2), (0 until 5).map { grid(5, 5, 2).variantIn(it) })
        assertEquals(listOf(4, 3, 2, 1, 0), (0 until 5).map { grid(5, 5, 4).variantIn(it) })
        // the rows above are in order
        assertEquals(listOf(7, 0, 1, 2, 3, 4, 5, 6, 8), (0 until 9).map { grid(9, 8, 1).variantIn(it) })
    }

    @Test
    fun aColumnAboveTheKey() {
        // 8 columns of 120 on a screen of 1080
        assertEquals(106, VariantGrid.popupLeft(226, 972, 120, 8, 1080))
        // 3 columns: room on the right, then none
        assertEquals(226, VariantGrid.popupLeft(226, 372, 120, 3, 1080))
        assertEquals(660, VariantGrid.popupLeft(900, 360, 120, 3, 1080))
        // the last key, narrower than a cell: against the edge of the screen
        assertEquals(720, VariantGrid.popupLeft(973, 360, 120, 3, 1080))
        // no column fits
        assertEquals(20, VariantGrid.popupLeft(100, 1060, 120, 8, 1080))
        assertEquals(0, VariantGrid.popupLeft(100, 1200, 120, 8, 1080))
    }
}
