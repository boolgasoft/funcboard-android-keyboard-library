package boolgasoft.funcboard.compose

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.State
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import boolgasoft.funcboard.KeyDef
import boolgasoft.funcboard.KeyHints
import boolgasoft.funcboard.KeyLabels
import boolgasoft.funcboard.KeyWidths
import boolgasoft.funcboard.KeyboardDef
import boolgasoft.funcboard.KeyboardEngine
import boolgasoft.funcboard.VariantGrid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * The keys' text, as a share of a key's height: 20 sp on a phone at the default height, larger
 * on a tablet, whose keys are taller. Never below MIN_KEY_TEXT_SP, on a very low keyboard.
 */
private const val KEY_TEXT_HEIGHT_RATIO = 0.45f
private const val MIN_KEY_TEXT_SP = 12f

/** Before the first layout: the size of a key's text at the default height on a phone. */
private const val FIRST_KEY_TEXT_SP = 20f

/** Text labels (Ctrl, Esc, F10) are reduced; a single glyph is not, and is bold. */
internal const val TEXT_LABEL_SCALE = 0.72f

/** Smallest size a label is shrunk to, as a share of its intended size. */
private const val MIN_LABEL_SCALE = 0.6f

/** Hints are sized on the keyboard's text, not on the key's label. */
private const val HINT_SCALE = 0.55f

/** A hint with little ink (an apostrophe, a dash, a superscript) is drawn larger, to be seen as well as an @. */
private const val SMALL_HINT_SCALE = 1.3f

/** Hints are measured at this size: at their own, rounded to whole pixels, * is small on some screens only. */
private const val INK_PX = 1000f

/** Opacity of the label of a key the host cannot type (the background stays). */
internal const val DIMMED_ALPHA = 0.4f

/** Before the first repeat of a held key, then between repeats. */
private const val REPEAT_FIRST_MS = 400L
private const val REPEAT_NEXT_MS = 55L

/**
 * One vibration per gesture: when a key is sent ([Feel.KEY], the host's length), or when a
 * long press opens the variants or locks Shift ([Feel.LONG_PRESS]), nothing at the release.
 */
private enum class Feel { KEY, LONG_PRESS }

/** A key sent, unless the host says otherwise: short, felt on most phones, not on all. */
const val DEFAULT_KEY_VIBRATION_MS = 20
private const val LONG_PRESS_VIBRATION_MS = 50

/** A share of the key's height: enough room for the sign, and the letter still looks centered. */
const val DEFAULT_LETTER_SHIFT = 0.08f

/**
 * A function key whose long press did something takes its long press colour until the finger
 * leaves it, and at least this long to be seen.
 */
private const val LONG_PRESS_FLASH_MS = 200L

/** The popup of variants stands above the keyboard: its shadow. */
private val POPUP_SHADOW = 6.dp

/** At most 8 columns of variants, as the upstream layouts. */
private const val MAX_VARIANT_COLUMNS = 8

/**
 * How far a finger held on a key moves before it slides to a variant. Not the system's touch slop:
 * half a key on some phones.
 */
private val SLIDE_START = 8.dp

/**
 * A finger that slides to a variant may go this far under the key, as a share of its height,
 * before it points at nothing.
 */
private const val UNDER_KEY_MARGIN = 0.25f

/** A key's halo: lines ever wider and fainter around its outline. */
private const val GLOW_STEPS = 4
private const val GLOW_ALPHA = 0.18f

/** What [Funcboard] was given to draw the keys and the popup of variants. */
@Immutable
internal class FuncboardLook(
    val letters: LetterKeyStyle,
    val functions: FunctionKeyStyle,
    val popup: PopupStyle,
    val keySpacing: Dp,
    val cornerRadius: Dp,
    val fontFamily: FontFamily?,
    val letterShift: Float,
)

internal val LocalFuncboardLook = staticCompositionLocalOf {
    FuncboardLook(FuncboardDefaults.letters(), FuncboardDefaults.functions(), FuncboardDefaults.popup(), 4.dp, 4.dp, null, 0f)
}

/**
 * The keyboard. It knows no layout: it receives a list of rows and draws them. There must
 * be no constant such as "4 rows" or "10 keys" here.
 *
 * Height: a share of the screen, whatever the number of rows, so that what is above does
 * not move when switching between letters, symbols and the special panel.
 *
 * The space between the keys, and around them, is the background the host gives (its
 * [modifier], or the view around it).
 *
 * @param letters the keys that type a character
 * @param functions the keys that do something, and every key of a panel
 * @param popup the popup of variants opened by a long press
 * @param contentPadding the space between the keyboard's edges and its keys; none by default.
 *   The keys' halo ([KeyOutline.glow]) is given room of its own, on top of it
 * @param keySpacing the space between two keys, and between two rows; the same in the popup
 *                   of variants. It is only seen: a tap in it goes to the key next to it
 * @param cornerRadius the corners of every key, the variants' included
 * @param onVibrate the host's vibration, given its length in ms; the keyboard only decides
 *                  when, and whether the user wants it
 * @param keyVibrationMs the length of a key's vibration; some phones do not feel a short
 *                       one (their motor has no time to start). A long press vibrates
 *                       50 ms, or this length when it is longer.
 * @param keyTextScale the size of the keys' text, against the one that follows their height
 *                     (1: as is); for a host's setting of the text size
 * @param fontFamily the font of the keys, their hints and the variants; the system's when null
 * @param letterShift how far below the middle of its key a label or an icon is drawn, as a share of
 *                    the key's height (0: in the middle), when the key has a sign at its top, to
 *                    leave that sign more room: a letter and its hint, Tab and its Esc. A key
 *                    without a sign, and the variants, keep theirs in the middle.
 */
@Composable
fun Funcboard(state: FuncboardState, modifier: Modifier = Modifier,
              letters: LetterKeyStyle = FuncboardDefaults.letters(),
              functions: FunctionKeyStyle = FuncboardDefaults.functions(),
              popup: PopupStyle = FuncboardDefaults.popup(),
              contentPadding: PaddingValues = PaddingValues(0.dp),
              keySpacing: Dp = 4.dp,
              cornerRadius: Dp = 4.dp,
              onVibrate: (Int) -> Unit = {},
              keyVibrationMs: Int = DEFAULT_KEY_VIBRATION_MS,
              keyTextScale: Float = 1f,
              fontFamily: FontFamily? = null,
              letterShift: Float = DEFAULT_LETTER_SHIFT) {
    val lOnVibrate by rememberUpdatedState(onVibrate)
    val lKeyMs by rememberUpdatedState(keyVibrationMs)
    val lVibrate = remember(state) {
        { feel: Feel ->
            if (state.settings.vibration) {
                lOnVibrate(when (feel) {
                    Feel.KEY -> lKeyMs
                    Feel.LONG_PRESS -> maxOf(LONG_PRESS_VIBRATION_MS, lKeyMs)
                })
            }
        }
    }
    val lMeasurer = rememberTextMeasurer()
    val lScope = rememberCoroutineScope()
    val lIcons = FUNCBOARD_ICONS.mapValues { rememberVectorPainter(it.value) }

    // Left to right in every language of the interface, the keys in the order of the file.
    val lLook = remember(letters, functions, popup, keySpacing, cornerRadius, fontFamily, letterShift) {
        FuncboardLook(letters, functions, popup, keySpacing, cornerRadius, fontFamily, letterShift)
    }
    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr,
        LocalFuncboardLook provides lLook) {
        Box(modifier) {
            val lKeyboard = state.keyboard
            if (lKeyboard != null) {
                key(lKeyboard) {
                    KeyGrid(state, lKeyboard, contentPadding, keySpacing, keyTextScale, lMeasurer, lIcons, lVibrate)
                }
            }
            val lVariants = state.variants
            if (lVariants != null) {
                VariantsPopup(state, lVariants, lMeasurer, lScope, lVibrate)
            }
        }
    }
}

@Composable
private fun KeyGrid(state: FuncboardState, keyboard: KeyboardDef, padding: PaddingValues,
                    spacing: Dp, textScale: Float, measurer: TextMeasurer, icons: Map<String, VectorPainter>,
                    vibrate: (Feel) -> Unit) {
    val lScreenHeight = screenSizePx().height
    val lWidths = remember(keyboard) { KeyWidths(keyboard, KeyWidths.DEFAULT_MIN_SIDE_WIDTH) }
    // Set by the layout, from the rows' height (the same for every key: one row a pixel taller
    // than another must not change its text); read by each key when it draws.
    val lKeyText = remember { KeyText() }
    // The halo of the keys along the edges reaches outside them: room for it, else it is cut.
    val lLook = LocalFuncboardLook.current
    val lGlow = maxOf(lLook.letters.outline?.glow ?: 0.dp, lLook.functions.outline?.glow ?: 0.dp)

    Layout(content = {
        for (lRow in keyboard.rows) {
            for (lKey in lRow) {
                // Two children per key: what is drawn, and what is touched, which is larger.
                val lCell = remember(lKey) { KeyCellState() }
                KeyCell(state, keyboard, lKey, lCell, lKeyText, measurer, icons)
                KeyTouchArea(state, keyboard, lKey, lCell, vibrate)
            }
        }
    }) { measurables, constraints ->
        val lRowCount = keyboard.rowCount()
        // The file may impose its row height; else a share of the screen for the whole keyboard.
        val lRowHeightDp = when {
            keyboard.rowHeightDp > 0f -> keyboard.rowHeightDp
            lRowCount == 0 -> 0f
            else -> lScreenHeight * state.settings.heightPercent / 100f / lRowCount / density
        }
        val lGap = spacing.toPx()
        // The padding inside the layout, not around it: the popup of variants is placed from
        // the keys' positions in it.
        val lPadLeft = (padding.calculateLeftPadding(LayoutDirection.Ltr) + lGlow).roundToPx()
        val lPadTop = (padding.calculateTopPadding() + lGlow).roundToPx()
        val lPadRight = (padding.calculateRightPadding(LayoutDirection.Ltr) + lGlow).roundToPx()
        val lPadBottom = (padding.calculateBottomPadding() + lGlow).roundToPx()
        val lAvailable = max(0, constraints.maxWidth - lPadLeft - lPadRight)
        val lHeight = (lRowCount * lRowHeightDp * density).roundToInt()
        // Each key owns a cell made of its own width and one gap after it. The grid is one gap
        // wider and taller than the keyboard, so that the last gap falls outside: the keys
        // reach the edges, and the columns stay aligned from one row to the next.
        val lUnit = (lAvailable + lGap) / lWidths.gridWidth()
        val lRowPitch = if (lRowCount == 0) 0f else (lHeight + lGap) / lRowCount
        lKeyText.letterWidth = max(0f, lUnit - lGap)
        lKeyText.keyHeight = max(0f, lRowPitch - lGap)
        if (lRowCount > 0) {
            // the system's font size counts too, as it did on the sp of a fixed size
            lKeyText.px = max(MIN_KEY_TEXT_SP.sp.toPx(), (lRowPitch - lGap) * KEY_TEXT_HEIGHT_RATIO * fontScale) * textScale
        }
        // What a gradient laid over the keyboard spans: the keyboard with its padding.
        val lTotalWidth = lPadLeft + lAvailable + lPadRight
        val lTotalHeight = lPadTop + lHeight + lPadBottom
        lKeyText.keyboard = Size(lTotalWidth.toFloat(), lTotalHeight.toFloat())

        var lNext = 0
        val lPlaced = ArrayList<Pair<androidx.compose.ui.layout.Placeable, IntOffset>>(measurables.size)
        for (lRowIdx in 0 until lRowCount) {
            val lTop = (lRowIdx * lRowPitch).roundToInt()
            val lBottom = ((lRowIdx + 1) * lRowPitch - lGap).roundToInt()
            // What is touched has no gap: each key takes half of the spaces around it, and those
            // at the ends take all there is up to the keyboard's edge (its padding, and the
            // empty ends of a row shorter than the others).
            val lTouchTop = if (lRowIdx == 0) 0 else lPadTop + (lRowIdx * lRowPitch - lGap / 2f).roundToInt()
            val lTouchBottom = if (lRowIdx == lRowCount - 1) lTotalHeight
                else lPadTop + ((lRowIdx + 1) * lRowPitch - lGap / 2f).roundToInt()
            var lTouchLeft = 0
            // A row shorter than the grid, with no key to fill it, is centred.
            var lX = (lAvailable + lGap - lWidths.rowWidth(lRowIdx) * lUnit) / 2f
            for (lKeyIdx in keyboard.rows[lRowIdx].indices) {
                val lCellWidth = lWidths.width(lRowIdx, lKeyIdx) * lUnit
                val lLeft = lX.roundToInt()
                val lRight = (lX + lCellWidth - lGap).roundToInt()
                val lPlaceable = measurables[lNext++].measure(Constraints.fixed(
                    max(0, lRight - lLeft), max(0, lBottom - lTop)))
                lPlaced.add(lPlaceable to IntOffset(lPadLeft + lLeft, lPadTop + lTop))
                lX += lCellWidth
                val lTouchRight = if (lKeyIdx == keyboard.rows[lRowIdx].lastIndex) lTotalWidth
                    else lPadLeft + (lX - lGap / 2f).roundToInt()
                val lTouch = measurables[lNext++].measure(Constraints.fixed(
                    max(0, lTouchRight - lTouchLeft), max(0, lTouchBottom - lTouchTop)))
                lPlaced.add(lTouch to IntOffset(lTouchLeft, lTouchTop))
                lTouchLeft = lTouchRight
            }
        }
        layout(lTotalWidth, lTotalHeight) {
            for ((lPlaceable, lPosition) in lPlaced) {
                lPlaceable.place(lPosition)
            }
        }
    }
    if (state.settings.keyPreview) {
        KeyPreviewBubble(state, lKeyText, measurer)
    }
}

/** What a key looks like, from the state of the keyboard. */
internal class KeyLook(
    val background: Color,
    val foreground: Color,
    val pressedBackground: Color,
    val pressedForeground: Color,
    val hintColor: Color,
    val text: String,
    val underlined: Boolean,
    val icon: String?,
    val dimmed: Boolean,
    /** The key as shown: itself, or its Shift version. */
    val shown: KeyDef,
    val hint: String?,
    val cornerSign: String?,
    /** The key has a sign at its top: its label or icon goes down a little (letterShift). */
    val lowered: Boolean,
    /** Combining marks on their dotted circle, or alone. */
    val dottedCircle: Boolean,
)

/** [text] as the host wants its combining mark: on its dotted circle, or alone. */
private fun circled(text: String, dottedCircle: Boolean): String =
    if (dottedCircle) text else KeyDef.withoutDottedCircle(text)

/**
 * How far to move [text], a mark drawn without its circle, for its ink to be where its advance
 * was: the mark stands over the space that replaces the circle, or beside it.
 *
 * @param end its ink ends where its advance did, instead of being in the middle of it
 */
internal fun markShift(text: String, circled: String, px: Float, advance: Float, end: Boolean = false): Float {
    if (text == circled) {
        return 0f
    }
    val lInk = inkBounds(text, INK_PX)
    if (lInk.width <= 0f) {
        return 0f
    }
    return if (end) advance - lInk.right / INK_PX * px else advance / 2f - (lInk.left + lInk.right) / 2f / INK_PX * px
}

/** On a panel, every key is drawn as a function key, characters included. */
private fun drawnAsFunction(keyboard: KeyboardDef, key: KeyDef): Boolean =
    key.isSpecial || keyboard.kind == "panel"

internal fun lookOf(state: FuncboardState, keyboard: KeyboardDef, key: KeyDef, look: FuncboardLook): KeyLook {
    // A read: the key is drawn again when the modifiers change.
    state.revision
    val lEngine = state.engine
    val lModifiers = lEngine.modifiers
    val lShifted = lModifiers.isShifted
    val lLanguage = state.labelLanguage
    val lName = key.special

    // On a panel, everything is a key: "/" and "|" there are characters, but tinting them
    // apart gave two white keys in a grey grid, which meant nothing to the user.
    val lFunctions = look.functions
    val lLetters = look.letters
    val lAsFunction = drawnAsFunction(keyboard, key)
    var lBackground = if (lAsFunction) lFunctions.background else lLetters.background
    var lForeground = if (lAsFunction) lFunctions.content else lLetters.content
    var lPressedBackground = if (lAsFunction) lFunctions.pressed else lLetters.pressed
    var lPressedForeground = if (lAsFunction) lFunctions.pressedContent else lLetters.pressedContent
    val lHintColor = if (lAsFunction) lFunctions.hint else lLetters.hint
    var lUnderlined = false
    // With the previews, the space bar has a sign of its own, for its bubble to show the same.
    var lIcon = (KeyLabels.iconOf(key) ?: if (lName == "space" && state.settings.keyPreview) "space" else null)
        ?.takeIf { it in FUNCBOARD_ICONS }

    // Purely visual: the emission applies the capital on its side. An explicit label does
    // not depend on the case, unless the file declares a key with Shift.
    val lShown = if (key.isSpecial || key.character == null || (key.label != null && key.shifted == null)) key
    else if (lShifted) key.withShift(lEngine.shiftCase()) else key

    var lText = when {
        lIcon != null || KeyLabels.isBlank(key) -> ""
        key.isSpecial -> KeyLabels.translate(key.displayLabel(), lLanguage) ?: ""
        else -> circled(lShown.displayLabel() ?: "", state.dottedCircle)
    }

    if (lName == "page") {
        // The page key of the symbols panel says where one is. On page 2 it takes the colour
        // of Ctrl and Alt when on, its neighbours on this panel: one colour for "on" here.
        lText = if (lShifted) "2/2" else "1/2"
        if (lShifted) {
            lBackground = lFunctions.armed
            lForeground = lFunctions.armedContent
        }
    } else if (lName == "shift" || lName == "ctrl" || lName == "alt" || lName == "meta") {
        // Active: armed for the next key only. Locked: held (Caps Lock, with its own icon).
        // Locked keys keep their colour under the finger: the long press on Shift locks it
        // while still held, as a long press locks a mouse button.
        val lActive = lModifiers.isActive(lName)
        val lLocked = lModifiers.isLocked(lName)
        lUnderlined = lActive
        if (lLocked) {
            lBackground = lFunctions.locked
            lForeground = lFunctions.lockedContent
            lPressedBackground = lFunctions.locked
            lPressedForeground = lFunctions.lockedContent
        } else if (lActive) {
            lBackground = lFunctions.armed
            lForeground = lFunctions.armedContent
        }
        if (lLocked && lName == "shift" && key.icon == null) {
            lIcon = KeyLabels.SHIFT_LOCK_ICON
        }
    }

    // For a character key, seen from its whole panel: no hint twice, and computed ones, which
    // depend on what the host can type.
    val lHint = if (key.isSpecial) key.hint else state.hints(lShifted)[key]

    val lCornerSign = if (lName == "space" && lEngine.hasImeSwitch()) state.imeSign else null

    // From the key at rest: a letter must not move when Shift changes its hint. On the symbols
    // panel, Shift is the second page, other keys altogether.
    val lHinted = if (key.isSpecial || keyboard.kind == "symbols") lHint != null else key in state.hints(false)
    val lLowered = lHinted || key.nav != null || lCornerSign != null

    return KeyLook(lBackground, lForeground, lPressedBackground, lPressedForeground, lHintColor,
        lText, lUnderlined, lIcon,
        !lEngine.isAvailable(key, lShifted), lShown, lHint, lCornerSign, lLowered, state.dottedCircle)
}

private fun isSingleGlyph(label: String?): Boolean {
    if (label.isNullOrEmpty()) {
        return false
    }
    // One code point: a char is 16 bits, a symbol out of the basic plane counts for two.
    return label.length == 1 || (label.length == 2 && label[0].isHighSurrogate() && label[1].isLowSurrogate())
}

/** The size of the keys' text, in px, which follows their height; and the keyboard's size. */
internal class KeyText {
    var px by mutableFloatStateOf(0f)
    /** The width of a key one unit wide, a letter's: that of the previews. */
    var letterWidth by mutableFloatStateOf(0f)
    /** The height of every key. */
    var keyHeight by mutableFloatStateOf(0f)
    var keyboard by mutableStateOf(Size.Zero)
}

/** Where a key is, and the size of its label, for the variants popup. */
internal class KeyCellState {
    var pressed by mutableStateOf(false)
    /** A function key whose long press did something: drawn in its long press colour. */
    var flash by mutableStateOf(false)
    var coordinates: LayoutCoordinates? = null
    /** Where the key is in the keyboard: what its part of a keyboard-wide brush depends on. */
    var position by mutableStateOf(Offset.Zero)
    /** Where what is touched is in the keyboard: the origin of the finger's positions. */
    var touchPosition = Offset.Zero
    var labelPx = 0f
}

/**
 * What a key is touched by: invisible, and larger than the key drawn, so that no tap between two
 * keys is lost. The space between the keys (keySpacing) is only seen.
 */
@Composable
private fun KeyTouchArea(state: FuncboardState, keyboard: KeyboardDef, key: KeyDef, cell: KeyCellState,
                         vibrate: (Feel) -> Unit) {
    val lLook = rememberUpdatedState(LocalFuncboardLook.current)
    Box(Modifier
        .onPlaced { cell.touchPosition = it.positionInParent() }
        .semantics { key.displayLabel()?.let { contentDescription = it } }
        .keyGestures(state, keyboard, key, cell, drawnAsFunction(keyboard, key), lLook, vibrate))
}

/** A key as drawn; [KeyTouchArea] receives the finger. */
@Composable
private fun KeyCell(state: FuncboardState, keyboard: KeyboardDef, key: KeyDef, cell: KeyCellState, text: KeyText,
                    measurer: TextMeasurer, icons: Map<String, VectorPainter>) {
    val lStyle = LocalFuncboardLook.current
    val lAsFunction = drawnAsFunction(keyboard, key)

    Box(Modifier
        .onPlaced {
            cell.coordinates = it
            cell.position = it.positionInParent()
        }
        .drawWithCache {
            val lLook = lookOf(state, keyboard, key, lStyle)
            val lKeyboardPx = if (text.px > 0f) text.px else FIRST_KEY_TEXT_SP.sp.toPx()
            val lHintPx = lKeyboardPx * HINT_SCALE
            val lCorner = CornerRadius(lStyle.cornerRadius.toPx())

            val lGlyph = key.isSpecial && isSingleGlyph(key.displayLabel())
            val lBasePx = if (lAsFunction && !lGlyph) lKeyboardPx * TEXT_LABEL_SCALE else lKeyboardPx

            cell.labelPx = lBasePx
            var lLabel: TextLayoutResult? = null
            // A tall glyph (Kannada, a stacked accent) only moves within its key.
            fun shiftOf(contentHeight: Float): Float = if (!lLook.lowered) 0f
            else min(size.height * lStyle.letterShift, max(0f, (size.height - contentHeight) / 2f))
            var lShift = 0f
            var lMarkShift = 0f
            if (lLook.text.isNotEmpty()) {
                val lPx = fitLabel(lLook.text, lBasePx, lGlyph, size)
                cell.labelPx = lPx
                lLabel = measure(measurer, lLook.text, TextStyle(fontSize = lPx.toSp(),
                    fontWeight = if (lGlyph) FontWeight.Bold else FontWeight.Normal,
                    fontFamily = lStyle.fontFamily,
                    textDecoration = if (lLook.underlined) TextDecoration.Underline else null))
                lShift = shiftOf(labelExtent(lLook.text, lPx, lGlyph).height)
                if (!lLook.dottedCircle && !key.isSpecial) {
                    lMarkShift = markShift(lLook.text, lLook.shown.displayLabel() ?: "", lPx,
                        lLabel.multiParagraph.maxIntrinsicWidth)
                }
            }
            // Read here, so that the cache follows a key moved or a keyboard resized.
            val lOutline = if (lAsFunction) lStyle.functions.outline else lStyle.letters.outline
            val lOutlineBrush = lOutline?.brush?.brushFor(Rect(cell.position, size), text.keyboard)
            val lOutlinePx = lOutline?.width?.toPx() ?: 0f
            val lGlowPx = lOutline?.glow?.toPx() ?: 0f
            // The hints move in by the outline's width: on it, they would be cut.
            val lHints = hintsOf(lLook, key, state.labelLanguage, measurer, lHintPx, lStyle.fontFamily, size, lOutlinePx)

            onDrawBehind {
                val lAlpha = if (lLook.dimmed) DIMMED_ALPHA else 1f
                val lForeground = if (cell.flash) lStyle.functions.longPressedContent
                else if (cell.pressed) lLook.pressedForeground else lLook.foreground
                drawKey(if (cell.flash) lStyle.functions.longPressed
                    else if (cell.pressed) lLook.pressedBackground else lLook.background,
                    lCorner, lOutlineBrush, lOutlinePx, lGlowPx)
                if (lLabel != null) {
                    // On whole pixels: the glyphs of two keys sit alike in their keys.
                    drawText(lLabel, color = lForeground, alpha = lAlpha, topLeft = Offset(
                        floor((size.width - floor(lLabel.multiParagraph.maxIntrinsicWidth)) / 2f + lMarkShift),
                        floor((size.height - lLabel.size.height) / 2f + lShift)))
                }
                val lIcon = lLook.icon?.let { icons[it] }
                if (lIcon != null) {
                    val lIconPx = lKeyboardPx.roundToInt().toFloat()
                    translate((size.width - lIconPx) / 2f, (size.height - lIconPx) / 2f + shiftOf(lIconPx)) {
                        with(lIcon) {
                            draw(Size(lIconPx, lIconPx), alpha = lAlpha, colorFilter = ColorFilter.tint(lForeground))
                        }
                    }
                }
                for (lHint in lHints) {
                    drawText(lHint.layout, color = lLook.hintColor, alpha = lAlpha, topLeft = lHint.topLeft)
                }
            }
        })
}

internal fun measure(measurer: TextMeasurer, text: String, style: TextStyle): TextLayoutResult =
    measurer.measure(text, style, TextOverflow.Visible, softWrap = false, maxLines = 1)

/**
 * Shrinks a label wider or taller than its key (Kannada or Telugu vowel signs...), down to
 * MIN_LABEL_SCALE, on the glyphs' real extent. The hint keeps the intended size.
 */
internal fun fitLabel(text: String, basePx: Float, bold: Boolean, room: Size): Float {
    if (room.width <= 0f || room.height <= 0f) {
        return basePx
    }
    val lExtent = labelExtent(text, basePx, bold)
    val lScale = min(1f, min(room.width / max(1f, lExtent.width), room.height / max(1f, lExtent.height)))
    return basePx * max(MIN_LABEL_SCALE, lScale)
}

/**
 * Little ink, measured at [INK_PX], as shares of the text's size: small both ways (' ^ - and the superscripts), or thin
 * and not tall (: ; ~). Not | or !, thin but as tall as a letter.
 */
private fun isSmallHint(ink: Rect): Boolean {
    val lLong = max(ink.width, ink.height) / INK_PX
    val lShort = min(ink.width, ink.height) / INK_PX
    return lLong < 0.43f || (lLong < 0.7f && lShort < 0.2f)
}

private class PlacedHint(val layout: TextLayoutResult, val topLeft: Offset)

/** The small signs in the corners of a key. */
private fun androidx.compose.ui.unit.Density.hintsOf(look: KeyLook, key: KeyDef, language: String?,
                                                     measurer: TextMeasurer, hintPx: Float, font: FontFamily?,
                                                     size: Size, inset: Float): List<PlacedHint> {
    val lResult = ArrayList<PlacedHint>(2)
    val lStyle = TextStyle(fontSize = hintPx.toSp(), fontFamily = font)

    // Top left: the long press of a special key (change panel, switch the input method); the
    // top right is for the long press of a character key.
    val lCorner = look.shown.nav ?: look.cornerSign
    if (lCorner != null) {
        val lLayout = measure(measurer, lCorner, lStyle)
        lResult.add(PlacedHint(lLayout, Offset(inset + hintPx * 0.25f, inset + hintPx - lLayout.firstBaseline)))
    }

    val lRight = size.width - inset - hintPx * 0.25f
    val lShownHint = look.hint ?: return lResult

    // The hint of a character key goes top right, as on a physical keyboard; that of a special
    // key (Esc on Tab) top left, with the other long presses of special keys.
    val lCircled = (if (key.isSpecial) KeyLabels.translate(lShownHint, language) else KeyDef.onDottedCircle(lShownHint))
        ?: return lResult
    val lText = if (key.isSpecial) lCircled else circled(lCircled, look.dottedCircle)
    if (lText.isEmpty()) {
        return lResult
    }
    var lPx = hintPx
    var lBaseline = hintPx
    if (!key.isSpecial) {
        val lInk = inkBounds(lText, INK_PX)
        if (isSmallHint(lInk)) {
            lPx = hintPx * SMALL_HINT_SCALE
            // its top stays where it was: it grows downwards
            lBaseline = hintPx + max(0f, -lInk.top) / INK_PX * hintPx * (SMALL_HINT_SCALE - 1f)
        }
    }
    var lLayout = measure(measurer, lText, TextStyle(fontSize = lPx.toSp(), fontFamily = font))
    // A hint wider than half the key (ZWNJ) is shrunk instead of being cut.
    val lMaxWidth = size.width * 0.5f
    if (lLayout.size.width > lMaxWidth) {
        lPx = lPx * lMaxWidth / lLayout.size.width
        lBaseline = min(lBaseline, lPx)
        lLayout = measure(measurer, lText, TextStyle(fontSize = lPx.toSp(), fontFamily = font))
    }
    lResult.add(PlacedHint(lLayout, Offset(
        if (key.isSpecial) inset + hintPx * 0.25f else lRight - lLayout.size.width + markShift(lText, lCircled, lPx, lLayout.size.width.toFloat(), end = true),
        inset + lBaseline - lLayout.firstBaseline)))
    return lResult
}

/**
 * Three behaviours, which never overlap: a tap sends the key; a long press opens its variants
 * if it has some; holding repeats it if it is marked "repeat". A key cannot have both variants
 * and repeat: they are the same gesture. With KeyboardSettings.slideToVariant, the finger that
 * opened the variants may slide to one.
 *
 * @param flashes whether a long press that did something shows the long press colour
 *                (function keys)
 */
private fun Modifier.keyGestures(state: FuncboardState, keyboard: KeyboardDef, key: KeyDef, cell: KeyCellState,
                                 flashes: Boolean, look: State<FuncboardLook>, vibrate: (Feel) -> Unit): Modifier = pointerInput(key) {
    coroutineScope {
        val lScope = this
        awaitEachGesture {
            val lDown = awaitFirstDown(requireUnconsumed = false)
            lDown.consume()
            cell.pressed = true
            var lLongPressFired = false
            var lReleased = false
            var lFlashSeen = false
            // The bubble of what this gesture sent, and the least time it is shown.
            var lPreview: KeyPreview? = null
            var lPreviewShown: Job? = null
            // The variants this gesture opened, when it may slide to one of them: where the finger
            // was, and whether it has moved since (a finger held still trembles).
            val lSlop = viewConfiguration.touchSlop
            var lAt = lDown.position
            var lSliding: VariantsRequest? = null
            var lOpenedAt = lAt
            var lSlid = false
            fun show(preview: KeyPreview?) {
                if (preview != null) {
                    state.showPreview(preview, lScope)
                    lPreview = preview
                    lPreviewShown = lScope.launch { delay(PREVIEW_MS) }
                }
            }

            val lPending: Job
            if (key.repeat) {
                // Sent at once, then again.
                show(previewOf(state, keyboard, key, look.value))
                state.press(key)
                vibrate(Feel.KEY)
                lPending = lScope.launch {
                    delay(REPEAT_FIRST_MS)
                    while (true) {
                        state.press(key)
                        delay(REPEAT_NEXT_MS)
                    }
                }
            } else {
                // Armed for every key: Shift uses it to lock. The answer tells whether the
                // gesture served: if not, the key leaves at the release, it must not become
                // mute when held.
                lPending = lScope.launch {
                    delay(state.settings.longPressDelayMs.toLong())
                    val lSent = longPressPreviewOf(state, keyboard, key)
                    lLongPressFired = longPress(state, key, cell)
                    if (lLongPressFired) {
                        show(lSent)
                        vibrate(Feel.LONG_PRESS)
                        val lRequest = state.variants
                        if (lRequest != null && lRequest.slides) {
                            lSliding = lRequest
                            lOpenedAt = lAt
                        }
                        if (flashes) {
                            // Not in lPending: the release cancels it, the flash must last.
                            cell.flash = true
                            lScope.launch {
                                delay(LONG_PRESS_FLASH_MS)
                                lFlashSeen = true
                                if (lReleased) {
                                    cell.flash = false
                                }
                            }
                        }
                    }
                }
            }

            // The finger leaving the key ends its pressed look, not the gesture.
            var lCancelled = false
            while (true) {
                val lChange = awaitPointerEvent().changes.firstOrNull { it.id == lDown.id } ?: break
                // a gesture the system takes back ends as a release already consumed
                lCancelled = !lChange.pressed && lChange.isConsumed
                lChange.consume()
                if (!lChange.pressed) {
                    break
                }
                lAt = lChange.position
                val lRequest = lSliding
                if (lRequest != null) {
                    lSlid = lSlid || (lAt - lOpenedAt).getDistance() > SLIDE_START.toPx()
                    if (lSlid) {
                        lRequest.finger = cell.touchPosition + lAt
                    }
                }
                if (lAt.x < -lSlop || lAt.y < -lSlop || lAt.x > size.width + lSlop || lAt.y > size.height + lSlop) {
                    cell.pressed = false
                }
            }

            cell.pressed = false
            lReleased = true
            if (lFlashSeen) {
                cell.flash = false
            }
            lPending.cancel()
            val lRequest = lSliding
            // unless the popup was closed meanwhile
            if (lRequest != null && state.variants === lRequest) {
                val lPointed = lRequest.pointed
                if (lCancelled) {
                    // the popup stays, to be tapped
                    lRequest.finger = null
                } else if (lPointed == VariantGrid.NONE) {
                    state.variants = null
                } else {
                    sendVariant(state, lRequest, lPointed, lScope)
                }
            }
            if (key.repeat) {
                // Already sent: only the end of the burst (the modifiers are released here).
                state.engine.repeatEnd()
            } else if (!lLongPressFired) {
                // before the key is sent: it releases Shift
                show(previewOf(state, keyboard, key, look.value))
                state.press(key)
                vibrate(Feel.KEY)
            }
            val lLast = lPreview
            if (lLast != null) {
                val lShown = lPreviewShown
                lScope.launch {
                    lShown?.join()
                    // unless another key has taken its place
                    if (state.preview === lLast) {
                        state.preview = null
                    }
                }
            }
        }
    }
}

private fun longPress(state: FuncboardState, key: KeyDef, cell: KeyCellState): Boolean {
    val lResult = state.engine.longPress(key)
    if (lResult is KeyboardEngine.LongPress.ShowVariants) {
        val lCoordinates = cell.coordinates
        val lPosition = lCoordinates?.positionInParent() ?: Offset.Zero
        val lSize = lCoordinates?.size ?: IntSize.Zero
        // the bubble of the key before would be under the popup
        state.preview = null
        val lHint = if (key.isSpecial) null else state.hints(state.engine.modifiers.isShifted)[key]
        state.variants = VariantsRequest(KeyHints.hintFirst(lResult.keys, lHint, lResult.variantsCase), lResult.variantsCase, lPosition.x.roundToInt(),
            lPosition.y.roundToInt(), lSize.width, lSize.height, cell.labelPx,
            ((lCoordinates?.positionInWindow()?.x ?: 0f) - lPosition.x).roundToInt(), state.settings.slideToVariant)
        return true
    }
    return lResult != KeyboardEngine.LongPress.NotHandled
}

/**
 * The variants of a long press, above the key: the standard gesture of a phone keyboard. Drawn
 * as a small keyboard, so that each variant shows where to touch: each one a key, spaced as the
 * keys, on the popup's background, in its border if any, with a shadow to stand above the
 * keyboard.
 *
 * @param scope outlives the popup: the bubble of the variant tapped stays a moment after it
 */
@Composable
private fun VariantsPopup(state: FuncboardState, request: VariantsRequest, measurer: TextMeasurer,
                          scope: CoroutineScope, vibrate: (Feel) -> Unit) {
    val lDensity = LocalDensity.current
    val lStyle = LocalFuncboardLook.current
    val lScreenWidth = screenSizePx().width
    // Each variant's cell holds half a spacing around its key: with the same half around them
    // all, the keys are one spacing apart and one spacing from the popup's edges. The whole
    // cell is touchable, the spaces included: no dead zone between two variants.
    val lPad = with(lDensity) { (lStyle.keySpacing / 2).roundToPx() }
    // The border is drawn inside the popup's edge: the keys move in as much.
    val lBorder = lStyle.popup.border
    val lBorderPx = if (lBorder == null) 0 else with(lDensity) { lBorder.width.roundToPx() }
    // Room around the popup for its shadow: a popup is its own window, which would cut it.
    val lShadow = with(lDensity) { POPUP_SHADOW.roundToPx() }
    val lKeyWidth = max(request.anchorWidth, with(lDensity) { 40.dp.roundToPx() })
    val lKeyHeight = max(request.anchorHeight, with(lDensity) { 44.dp.roundToPx() })
    val lCount = request.keys.size
    // Past one line, the popup wraps: the 16 variants of the "." key would leave the screen.
    val lColumns = max(1, min(MAX_VARIANT_COLUMNS, min(lCount, (lScreenWidth - (lPad + lBorderPx) * 2) / lKeyWidth)))
    val lRowCount = (lCount + lColumns - 1) / lColumns
    val lPopupSize = Size((lColumns * lKeyWidth + (lPad + lBorderPx) * 2).toFloat(),
        (lRowCount * lKeyHeight + (lPad + lBorderPx) * 2).toFloat())

    // The popup in the keyboard, its shadow aside.
    val lPopupTop = request.anchorY - lKeyHeight * lRowCount - (lPad + lBorderPx) * 2

    // Above the key, moved left to stay on the screen when the key is near its edge. When the
    // finger slides, the first variant stays above it all the same, the others around.
    val lKeyLeft = request.keyboardLeft + request.anchorX
    val lPopupWidth = lPopupSize.width.toInt()
    val lPopupLeft = (if (request.slides) VariantGrid.popupLeft(lKeyLeft, lPopupWidth, lKeyWidth, lColumns, lScreenWidth)
        else min(lKeyLeft, max(0, lScreenWidth - lPopupWidth))) - request.keyboardLeft
    val lGrid = remember(request, lPopupLeft, lPopupTop) {
        val lLeft = lPopupLeft + lPad + lBorderPx
        val lHome = if (request.slides) ((request.anchorX + request.anchorWidth / 2 - lLeft) / lKeyWidth).coerceIn(0, lColumns - 1) else 0
        VariantGrid(lCount, lColumns, lLeft.toFloat(), (lPopupTop + lPad + lBorderPx).toFloat(),
            lKeyWidth.toFloat(), lKeyHeight.toFloat(),
            request.anchorY + request.anchorHeight * (1 + UNDER_KEY_MARGIN), lHome).also { request.grid = it }
    }

    val lPosition = remember(request, lPopupLeft, lPopupTop) {
        object : PopupPositionProvider {
            override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize,
                                           layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
                // the room of the shadow may leave the screen
                return IntOffset(anchorBounds.left + lPopupLeft - lShadow, anchorBounds.top + lPopupTop - lShadow)
            }
        }
    }

    Popup(popupPositionProvider = lPosition, onDismissRequest = { state.variants = null },
        properties = PopupProperties(focusable = true)) {
        CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr,
            LocalFuncboardLook provides lStyle) {
            val lShape = RoundedCornerShape(lStyle.cornerRadius)
            val lGlowPx = with(lDensity) { lStyle.popup.glow.toPx() }
            val lCorner = with(lDensity) { CornerRadius(lStyle.cornerRadius.toPx()) }
            Box(Modifier.padding(POPUP_SHADOW)) {
                Column(Modifier
                    // the halo, before the shadow, which cuts what is drawn after it
                    .then(if (lBorder != null && lGlowPx > 0f) Modifier.drawBehind {
                        drawGlow(lBorder.brush, lCorner, lBorderPx.toFloat(), lGlowPx)
                    } else Modifier)
                    .shadow(POPUP_SHADOW, lShape)
                    .background(lStyle.popup.background, lShape)
                    .then(if (lBorder != null) Modifier.border(lBorder, lShape) else Modifier)
                    .padding(with(lDensity) { (lPad + lBorderPx).toDp() })) {
                    // The first row is the closest to the key, so at the BOTTOM: the most
                    // common variants stay under the finger.
                    for (lRow in lRowCount - 1 downTo 0) {
                        Row {
                            val lLast = min((lRow + 1) * lColumns, lCount)
                            for (lIdx in lRow * lColumns until lLast) {
                                // where the variant's key is in the popup: its part of a brush
                                // laid over the popup
                                val lKey = Rect(Offset((lPad + lBorderPx + (lIdx - lRow * lColumns) * lKeyWidth + lPad).toFloat(),
                                    (lPad + lBorderPx + (lRowCount - 1 - lRow) * lKeyHeight + lPad).toFloat()),
                                    Size((lKeyWidth - lPad * 2).toFloat(), (lKeyHeight - lPad * 2).toFloat()))
                                VariantCell(state, request, lGrid.variantIn(lIdx), measurer, lKeyWidth,
                                    lKeyHeight, lPad, lKey, lPopupSize, scope, vibrate)
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * A key's shape: its halo first, lines ever wider and fainter centred on its edge (the key
 * covers their inner half); the key; then its outline, inside its edge.
 */
private fun DrawScope.drawKey(fill: Color, corner: CornerRadius, outline: Brush?, outlinePx: Float, glowPx: Float) {
    if (outline != null && glowPx > 0f) {
        drawGlow(outline, corner, outlinePx, glowPx)
    }
    drawRoundRect(fill, cornerRadius = corner)
    if (outline != null && outlinePx > 0f) {
        // a stroke is centred on its path
        val lHalf = outlinePx / 2f
        translate(lHalf, lHalf) {
            drawRoundRect(outline, size = Size(size.width - outlinePx, size.height - outlinePx),
                cornerRadius = CornerRadius(max(0f, corner.x - lHalf)), style = Stroke(outlinePx))
        }
    }
}

/** A halo along the edge of what is drawn: lines ever wider and fainter, centred on it. */
private fun DrawScope.drawGlow(brush: Brush, corner: CornerRadius, linePx: Float, glowPx: Float) {
    for (lStep in GLOW_STEPS downTo 1) {
        drawRoundRect(brush, cornerRadius = corner, alpha = GLOW_ALPHA,
            style = Stroke(linePx + glowPx * 2f * lStep / GLOW_STEPS))
    }
}

/** What a variant shows. */
private class VariantLook(state: FuncboardState, request: VariantsRequest, variant: KeyDef) {
    private val mShown = request.variantsCase?.let { variant.toUpperCase(it) } ?: variant
    /** With its dotted circle, if it has one. */
    val label: String = mShown.displayLabel() ?: ""
    val text: String = (if (variant.isSpecial) KeyLabels.translate(label, state.labelLanguage)
        else circled(label, state.dottedCircle)) ?: ""
    val available: Boolean = state.engine.isAvailable(mShown, false)
}

/**
 * Sends the variant [index], closes the popup and shows the variant's bubble.
 *
 * @param scope outlives the popup: the bubble stays a moment after it
 */
private fun sendVariant(state: FuncboardState, request: VariantsRequest, index: Int, scope: CoroutineScope) {
    val lVariant = request.keys[index]
    // before the variant is sent: it releases the modifiers
    val lShown = VariantLook(state, request, lVariant)
    val lKeyboard = state.engine.getKeyboard()
    val lModifiers = if (lKeyboard == null) emptyList()
        else modifierParts(state, lKeyboard, state.engine.combinationWith(lVariant))
    state.variants = null
    state.engine.emit(lVariant)

    if (!state.settings.keyPreview || lShown.text.isEmpty()) {
        return
    }
    val lPreview = KeyPreview(lModifiers + PreviewPart(lShown.text, null,
        if (lVariant.isSpecial || state.dottedCircle) null else lShown.label),
        false, lVariant.isSpecial || lModifiers.isNotEmpty(), !lShown.available)
    state.showPreview(lPreview, scope)
    scope.launch {
        delay(PREVIEW_MS)
        if (state.preview === lPreview) {
            state.preview = null
        }
    }
}

/** One variant: a key inset by [padPx] in its cell, which is touchable as a whole. */
@Composable
private fun VariantCell(state: FuncboardState, request: VariantsRequest, index: Int, measurer: TextMeasurer,
                        widthPx: Int, heightPx: Int, padPx: Int, keyRect: Rect, popupSize: Size,
                        scope: CoroutineScope, vibrate: (Feel) -> Unit) {
    val lDensity = LocalDensity.current
    val lBoard = LocalFuncboardLook.current
    val lVariant = request.keys[index]
    val lShown = VariantLook(state, request, lVariant)
    val lText = lShown.text

    // One line: a word (Echap) wider than the key is shrunk instead of wrapping.
    val lStyle = with(lDensity) { TextStyle(fontSize = request.textPx.toSp(), fontFamily = lBoard.fontFamily) }
    val lTextWidth = remember(lText, lStyle) { measure(measurer, lText, lStyle).size.width }
    val lRoom = (widthPx - padPx * 2) * 0.9f
    val lPx = if (lTextWidth > lRoom) request.textPx * lRoom / lTextWidth else request.textPx
    val lMarkShift = if (lVariant.isSpecial) 0f else markShift(lText, lShown.label, lPx, lTextWidth * lPx / request.textPx)

    val lInteraction = remember { MutableInteractionSource() }
    val lTouched by lInteraction.collectIsPressedAsState()
    val lPressed = lTouched || request.pointed == index

    // Same feedback as the keys while pressed. Dimmed but still clickable, like the keys: the
    // label only, the key stays.
    Box(Modifier
        .size(with(lDensity) { widthPx.toDp() }, with(lDensity) { heightPx.toDp() })
        .clickable(lInteraction, indication = null) {
            vibrate(Feel.KEY)
            sendVariant(state, request, index, scope)
        }
        .padding(with(lDensity) { padPx.toDp() })
        .drawWithCache {
            val lOutline = lBoard.popup.keyOutline
            val lBrush = lOutline?.brush?.brushFor(keyRect, popupSize)
            val lOutlinePx = lOutline?.width?.toPx() ?: 0f
            val lGlowPx = lOutline?.glow?.toPx() ?: 0f
            val lCorner = CornerRadius(lBoard.cornerRadius.toPx())
            onDrawBehind {
                drawKey(if (lPressed) lBoard.popup.pressed else lBoard.popup.key, lCorner, lBrush, lOutlinePx, lGlowPx)
            }
        },
        contentAlignment = Alignment.Center) {
        BasicText(lText, modifier = Modifier.offset { IntOffset(lMarkShift.roundToInt(), 0) }.alpha(if (lShown.available) 1f else DIMMED_ALPHA), style = with(lDensity) {
            TextStyle(fontSize = lPx.toSp(), fontFamily = lBoard.fontFamily,
                color = if (lPressed) lBoard.popup.pressedContent else lBoard.popup.keyContent)
        }, maxLines = 1, softWrap = false, overflow = TextOverflow.Visible)
    }
}
