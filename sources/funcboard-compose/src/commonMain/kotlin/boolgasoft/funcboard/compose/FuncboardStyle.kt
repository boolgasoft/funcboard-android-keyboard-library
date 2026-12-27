package boolgasoft.funcboard.compose

import androidx.compose.foundation.BorderStroke
import androidx.compose.runtime.Immutable
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

// The looks given to [Funcboard]: one per kind of key, and one for the popup of variants.
// Each colour goes with the colour of what is drawn on it (label, icon): `background` and
// `content`, `pressed` and `pressedContent`...
//
// Plain classes, not data classes: an option can be added later without breaking the code
// compiled against these (a data class would change its copy() and componentN()).

/**
 * A paint that may change across the keyboard: given where a key is, the brush it is drawn
 * with. A gradient laid over the whole keyboard gives each key the part of it under the key.
 */
fun interface KeyboardBrush {

    /**
     * @param key the key's bounds in the keyboard, its padding included
     * @param keyboard the keyboard's size
     * @return a brush in the key's own coordinates: (0, 0) is the key's top left corner
     */
    fun brushFor(key: Rect, keyboard: Size): Brush

    companion object {
        /** The same colour on every key. */
        fun solid(color: Color): KeyboardBrush {
            val lBrush = SolidColor(color)
            return KeyboardBrush { _, _ -> lBrush }
        }

        /**
         * [colors] spread evenly from the keyboard's left edge to its right edge: a key on the
         * left takes the first, a key on the right the last, a wide key a part of the gradient.
         */
        fun horizontal(colors: List<Color>): KeyboardBrush {
            require(colors.isNotEmpty()) { "No colour" }
            val lColors = if (colors.size == 1) listOf(colors[0], colors[0]) else colors.toList()
            return KeyboardBrush { key, keyboard ->
                if (keyboard.width <= 0f) SolidColor(lColors[0])
                else Brush.horizontalGradient(lColors, startX = -key.left, endX = keyboard.width - key.left)
            }
        }
    }
}

/**
 * A line around each key of a kind, inside its edge.
 *
 * @property width the line's width
 * @property brush its colour, which may change across the keyboard ([KeyboardBrush.horizontal])
 * @property glow a halo around the line, as wide on each side; keep it within half the spacing
 *                between the keys, or a key draws over its neighbour's halo; none when 0. The
 *                keyboard leaves it room along its edges, on top of its contentPadding
 */
@Immutable
class KeyOutline(
    val width: Dp,
    val brush: KeyboardBrush,
    val glow: Dp = 0.dp,
) {
    fun copy(
        width: Dp = this.width,
        brush: KeyboardBrush = this.brush,
        glow: Dp = this.glow,
    ): KeyOutline = KeyOutline(width, brush, glow)
}

/**
 * A key that types a character.
 *
 * @property background the key at rest
 * @property pressed the key under the finger; its long press opens the popup of variants
 * @property hint the small sign in its top right corner (another character it gives)
 * @property outline a line around the key, whatever its state; none when null
 */
@Immutable
class LetterKeyStyle(
    val background: Color,
    val content: Color,
    val pressed: Color,
    val pressedContent: Color,
    val hint: Color,
    val outline: KeyOutline? = null,
) {
    fun copy(
        background: Color = this.background,
        content: Color = this.content,
        pressed: Color = this.pressed,
        pressedContent: Color = this.pressedContent,
        hint: Color = this.hint,
        outline: KeyOutline? = this.outline,
    ): LetterKeyStyle = LetterKeyStyle(background, content, pressed, pressedContent, hint, outline)
}

/**
 * A key that does something (Shift, Ctrl, arrows, Enter, space…), and every key of a panel.
 *
 * @property background the key at rest
 * @property pressed the key under the finger
 * @property hint the small sign in its top left corner (Esc on Tab, the panel of a long press)
 * @property armed a modifier armed for the next key only (Shift, Ctrl, Alt, Meta), the second
 *                 page of a panel
 * @property locked a modifier held until pressed again (Caps Lock)
 * @property longPressed a key whose long press did something (Ctrl sent alone, Esc from Tab,
 *                       another panel...), while the finger stays on it; the locked colour
 *                       when not given
 * @property outline a line around the key, whatever its state; none when null
 */
@Immutable
class FunctionKeyStyle(
    val background: Color,
    val content: Color,
    val pressed: Color,
    val pressedContent: Color,
    val hint: Color,
    val armed: Color,
    val armedContent: Color,
    val locked: Color,
    val lockedContent: Color,
    val longPressed: Color = locked,
    val longPressedContent: Color = lockedContent,
    val outline: KeyOutline? = null,
) {
    fun copy(
        background: Color = this.background,
        content: Color = this.content,
        pressed: Color = this.pressed,
        pressedContent: Color = this.pressedContent,
        hint: Color = this.hint,
        armed: Color = this.armed,
        armedContent: Color = this.armedContent,
        locked: Color = this.locked,
        lockedContent: Color = this.lockedContent,
        longPressed: Color = this.longPressed,
        longPressedContent: Color = this.longPressedContent,
        outline: KeyOutline? = this.outline,
    ): FunctionKeyStyle = FunctionKeyStyle(background, content, pressed, pressedContent, hint,
        armed, armedContent, locked, lockedContent, longPressed, longPressedContent, outline)
}

/**
 * The popup of variants opened by a long press: a small keyboard, one key per variant.
 *
 * @property background the popup behind its keys, as the keyboard's background behind its own
 * @property key a variant
 * @property pressed the variant under the finger
 * @property border a line around the popup, inside its edge; none when null
 * @property glow a halo around the border, as wide on each side; none when 0 or without border
 * @property keyOutline a line around each variant, its brush laid over the popup; none when null
 */
@Immutable
class PopupStyle(
    val background: Color,
    val key: Color,
    val keyContent: Color,
    val pressed: Color,
    val pressedContent: Color,
    val border: BorderStroke? = null,
    val glow: Dp = 0.dp,
    val keyOutline: KeyOutline? = null,
) {
    fun copy(
        background: Color = this.background,
        key: Color = this.key,
        keyContent: Color = this.keyContent,
        pressed: Color = this.pressed,
        pressedContent: Color = this.pressedContent,
        border: BorderStroke? = this.border,
        glow: Dp = this.glow,
        keyOutline: KeyOutline? = this.keyOutline,
    ): PopupStyle = PopupStyle(background, key, keyContent, pressed, pressedContent, border, glow, keyOutline)
}

/**
 * What [Funcboard] uses when nothing is given: light keys on a light-grey keyboard, as most
 * phone keyboards; violet when pressed or armed, orange when locked or long pressed.
 */
object FuncboardDefaults {

    fun letters(): LetterKeyStyle = LetterKeyStyle(
        background = Color(0xFFF2F4F7),
        content = Color(0xFF12151A),
        pressed = Color(0xFF5D4B75),
        pressedContent = Color(0xFFDDDDDD),
        hint = Color(0xFF888888),
    )

    fun functions(): FunctionKeyStyle = FunctionKeyStyle(
        background = Color(0xFFCFD3D8),
        content = Color(0xFF20242A),
        pressed = Color(0xFF5D4B75),
        pressedContent = Color(0xFFDDDDDD),
        hint = Color(0xFF888888),
        armed = Color(0xFF5D4B75),
        armedContent = Color(0xFFFFFFFF),
        locked = Color(0xFF733100),
        lockedContent = Color(0xFFFFFFFF),
    )

    fun popup(): PopupStyle = PopupStyle(
        background = Color(0xFFCFD3D8),
        key = Color(0xFFF2F4F7),
        keyContent = Color(0xFF12151A),
        pressed = Color(0xFF5D4B75),
        pressedContent = Color(0xFFDDDDDD),
    )
}
