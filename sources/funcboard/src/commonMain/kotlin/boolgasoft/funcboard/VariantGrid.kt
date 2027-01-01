package boolgasoft.funcboard

import kotlin.math.floor

/**
 * Where the variants of a long press are, and which one a finger that slides points at
 * ([KeyboardSettings.slideToVariant]). In pixels of the keyboard; the first row is the lowest,
 * the closest to the key.
 *
 * For the `funcboard-compose` module, not for applications: it may change without notice.
 *
 * @property count the number of variants
 * @property columns the variants of a full row; not more than [count]
 * @property left the left edge of the first column
 * @property top the top edge of the highest row
 * @property home the column of the first variant, above the key: the next ones are on its right,
 *   then on its left, the closest first. The rows above the lowest are in order
 * @property keyBottom below it, the finger points at nothing: the way to change one's mind
 */
class VariantGrid(
    val count: Int,
    val columns: Int,
    val left: Float,
    val top: Float,
    val cellWidth: Float,
    val cellHeight: Float,
    val keyBottom: Float,
    val home: Int = 0,
) {
    private val mRows = (count + columns - 1) / columns

    /**
     * The index of the variant a finger at ([x], [y]) points at, or [NONE]. The column above the
     * finger, which may stay on the key: it does not hide the variants. Past an edge, the last
     * one. The lowest row until the finger is above it.
     */
    fun at(x: Float, y: Float): Int {
        if (count == 0 || y > keyBottom) {
            return NONE
        }
        val lColumn = floor((x - left) / cellWidth).toInt().coerceIn(0, columns - 1)
        val lRow = floor((top + mRows * cellHeight - y) / cellHeight).toInt().coerceIn(0, mRows - 1)
        // the highest row may be shorter than the others
        val lCell = minOf(lRow * columns + lColumn, count - 1)
        return if (lRow == 0) variantIn(lCell) else lCell
    }

    /**
     * The variant in the cell [cell], counted from the left, the lowest row first; the variants
     * of the lowest row only are moved.
     */
    fun variantIn(cell: Int): Int = when {
        cell >= columns -> cell
        cell >= home -> cell - home
        else -> columns - 1 - cell
    }

    companion object {
        /** No variant. */
        const val NONE = -1

        /**
         * The left edge of a popup [width] wide, on a screen from 0 to [screenWidth]: with a column
         * right above the key at [keyLeft], the first one that lets it stay on the screen; else
         * as close as it can.
         */
        fun popupLeft(keyLeft: Int, width: Int, cellWidth: Int, columns: Int, screenWidth: Int): Int {
            for (lColumn in 0 until columns) {
                val lLeft = keyLeft - lColumn * cellWidth
                if (lLeft >= 0 && lLeft + width <= screenWidth) {
                    return lLeft
                }
            }
            return keyLeft.coerceIn(0, maxOf(0, screenWidth - width))
        }
    }
}
