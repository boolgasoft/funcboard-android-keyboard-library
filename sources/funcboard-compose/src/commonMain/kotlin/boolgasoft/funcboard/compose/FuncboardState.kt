package boolgasoft.funcboard.compose

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import boolgasoft.funcboard.KeyDef
import boolgasoft.funcboard.KeyHints
import boolgasoft.funcboard.KeyboardDef
import boolgasoft.funcboard.KeyboardEngine
import boolgasoft.funcboard.KeyboardSettings
import boolgasoft.funcboard.OnKeyboardListener
import boolgasoft.funcboard.VariantGrid
import kotlin.time.Clock
import kotlin.time.ExperimentalTime

/** The variants of a long press, and the key they open from, in pixels of the keyboard. */
internal class VariantsRequest(
    val keys: List<KeyDef>,
    val variantsCase: String?,
    val anchorX: Int,
    val anchorY: Int,
    val anchorWidth: Int,
    val anchorHeight: Int,
    /** The size of the key's label: the variants are shown at that size. */
    val textPx: Float,
    /** The left edge of the keyboard in its window. */
    val keyboardLeft: Int,
    /** KeyboardSettings.slideToVariant, when the variants opened. */
    val slides: Boolean,
) {
    /** Where the variants are; null until the popup is composed. */
    var grid by mutableStateOf<VariantGrid?>(null)

    /**
     * Where the finger is, in the keyboard, when it chooses the variant: on the middle of the key
     * until it slides; null when the variants are to be tapped.
     */
    var finger by mutableStateOf(if (slides) Offset(anchorX + anchorWidth / 2f, anchorY + anchorHeight / 2f) else null)

    /** The variant the finger points at, or VariantGrid.NONE. */
    val pointed: Int
        get() {
            val lFinger = finger ?: return VariantGrid.NONE
            // released before the popup is seen: the first one, which it would have lit
            return grid?.at(lFinger.x, lFinger.y) ?: 0
        }
}

/**
 * What the keyboard shows and what its host tells it; [Funcboard] draws it. Only [show] is
 * needed: what the host can type and the input method switch are optional.
 */
@Stable
class FuncboardState {

    internal val engine = KeyboardEngine()

    /** Grows when the modifiers or what the host can type change: the keys read it. */
    internal var revision by mutableIntStateOf(0)
        private set

    internal var keyboard by mutableStateOf<KeyboardDef?>(null)
        private set

    internal var labelLanguage by mutableStateOf<String?>(null)
        private set

    /** The user's settings: height, long press delay, vibration, preview of the keys, slide to a variant. */
    var settings by mutableStateOf(KeyboardSettings())

    /**
     * Shows a combining mark (Thai, Hindi...) on a dotted circle, which says where the letter goes;
     * false: the mark alone. [KeyboardDef.circledMark] tells whether a layout has any.
     */
    var dottedCircle by mutableStateOf(true)

    internal var imeSign by mutableStateOf<String?>(null)
        private set

    internal var variants by mutableStateOf<VariantsRequest?>(null)

    /** The bubble shown (KeyboardSettings.keyPreview), or null. */
    internal var preview by mutableStateOf<KeyPreview?>(null)

    /** The hints of the panel shown, without and with Shift; emptied when it changes. */
    private val mHints = HashMap<Boolean, Map<KeyDef, String>>()

    /** The hint of each character key that shows one, by its key at rest (KeyHints). */
    internal fun hints(shifted: Boolean): Map<KeyDef, String> {
        val lKeyboard = keyboard ?: return emptyMap()
        return mHints.getOrPut(shifted) {
            KeyHints.shown(lKeyboard, shifted, engine.getAvailableCharacters())
        }
    }

    init {
        engine.modifiers.setOnChange { revision++ }
    }

    fun setOnKeyboardListener(listener: OnKeyboardListener?) {
        engine.setOnKeyboardListener(listener)
    }

    /**
     * Shows a keyboard, Shift released.
     *
     * @param labelLanguage the language the words of special keys follow (Del, Suppr, Entf):
     *                      the letters layout's, shared by its other panels; null: English
     */
    fun show(keyboard: KeyboardDef?, labelLanguage: String? = null) {
        engine.setKeyboard(keyboard)
        this.keyboard = keyboard
        this.labelLanguage = labelLanguage
        mHints.clear()
        preview = null
        variants = null
        revision++
    }

    /**
     * The characters the host can type, or null to show every key normally. A key whose
     * character is missing is dimmed, but stays clickable.
     */
    fun setAvailableCharacters(available: Set<Int>?) {
        engine.setAvailableCharacters(available)
        mHints.clear()
        revision++
    }

    /**
     * The host's target has an input method with two modes (Korean: en / hangul): the long
     * press on the space bar switches them, shown by [sign] in its top left corner -- where
     * the switch leads. Null: no switch. Letters and symbols only, not the special panel.
     */
    fun setImeSwitch(sign: String?) {
        imeSign = sign
        engine.setImeSwitch(sign != null)
        revision++
    }

    /**
     * The modifiers armed for the next key, as KeyModifiers flags, for something the host sends
     * itself: Ctrl + a mouse click. A locked Shift (Caps Lock) does not count. Once used, call
     * [consumeModifiers].
     */
    fun armedModifiers(): Int = engine.armedModifiers()

    /** Releases the armed modifiers, as after a key. A locked Shift stays. */
    fun consumeModifiers() = engine.consumeModifiers()

    /** Locks Shift (to show the Shift layer, without touching the keyboard). */
    fun lockShift() {
        engine.modifiers.lockShift()
    }

    @OptIn(ExperimentalTime::class)
    internal fun press(key: KeyDef) {
        variants = null
        engine.press(key, Clock.System.now().toEpochMilliseconds())
    }
}
