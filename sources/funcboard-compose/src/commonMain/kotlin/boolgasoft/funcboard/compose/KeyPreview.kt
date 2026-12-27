package boolgasoft.funcboard.compose

import androidx.compose.foundation.layout.Spacer
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.VectorPainter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import boolgasoft.funcboard.KeyDef
import boolgasoft.funcboard.KeyLabels
import boolgasoft.funcboard.KeyboardDef
import kotlin.math.max
import kotlin.math.min

// The bubble above the keyboard, out of the fingers' way (KeyboardSettings.keyPreview): what
// has just been sent, a key, a variant or a long press (Esc from Tab, Alt alone). It opens when the
// key is sent, so at the release: a key held for its variants shows nothing. One at a time, each
// taking the place of the last. Drawn by the keyboard itself, not in a window of its own as the
// popup of variants: one opens at each key.

/** A bubble is shown at least this long, and as long as the finger stays (repeat, long press). */
internal const val PREVIEW_MS = 300L

/** The bubble's text, against the keys'. */
private const val PREVIEW_TEXT_SCALE = 1.8f

/** A bubble is wider than a letter, unless the letters are already this wide (tablet, panel). */
private const val PREVIEW_WIDTH_SCALE = 1.6f
private val WIDE_KEY = 48.dp

/** Taller than a key: there is room above the keyboard. */
private const val PREVIEW_HEIGHT_SCALE = 1.2f

/** The line from a bubble to its key: thin and faint, the keys it crosses stay readable. */
private val LINE_WIDTH = 2.dp
private const val LINE_ALPHA = 0.6f

/** The popup's border may be wide: around each key pressed, a thin line is enough. */
private val MAX_PREVIEW_BORDER = 1.5.dp

private const val SHADOW_STEPS = 3
private const val SHADOW_ALPHA = 0.08f
private val SHADOW_WIDTH = 3.dp

/** They send nothing when tapped, and what they do shows on the keyboard. */
private val SILENT_KEYS = setOf("shift", "ctrl", "alt", "meta", "page", "panel", "symbols", "letters")

/** A text or an icon. [circled] is the text on its dotted circle, when it is shown without. */
internal class PreviewPart(val text: String?, val icon: String?, val circled: String? = null)

/**
 * What a bubble shows.
 *
 * @property sentByLongPress what a long press has sent, in the long press colour
 * @property word a word (Esc, F5), smaller than a character
 * @property key the bounds of the key or of the variant, in pixels of the keyboard
 * @property tied whether a line ties it to its key: not to a variant, whose popup has closed
 */
internal class KeyPreview(
    val parts: List<PreviewPart>,
    val sentByLongPress: Boolean,
    val word: Boolean,
    val dimmed: Boolean,
    val key: Rect,
    val tied: Boolean = true,
)

/** The bubble of a key about to be sent, as the key is now (Shift...); null when it has none. */
internal fun previewOf(state: FuncboardState, keyboard: KeyboardDef, key: KeyDef, cell: KeyCellState,
                       look: FuncboardLook): KeyPreview? {
    if (!state.settings.keyPreview || key.special in SILENT_KEYS) {
        return null
    }
    val lLook = lookOf(state, keyboard, key, look)
    val lPart = when {
        lLook.icon != null -> PreviewPart(null, lLook.icon)
        lLook.text.isNotEmpty() -> PreviewPart(lLook.text, null,
            if (key.isSpecial || lLook.dottedCircle) null else lLook.shown.displayLabel())
        else -> return null
    }
    return KeyPreview(listOf(lPart), false, key.isSpecial, lLook.dimmed, boundsOf(cell))
}

/**
 * The bubble of what a long press on [key] sends at once; null when it sends nothing. To be
 * asked before the long press: it releases the modifiers, and the host changes the sign of the
 * input method.
 */
internal fun longPressPreviewOf(state: FuncboardState, keyboard: KeyboardDef, key: KeyDef, cell: KeyCellState): KeyPreview? {
    if (!state.settings.keyPreview || !key.isSpecial) {
        return null
    }
    val lName = key.special
    val lParts = when {
        lName == "ctrl" || lName == "alt" || lName == "meta" -> {
            val lArmed = state.engine.modifiers.snapshot()
            listOfNotNull(
                PreviewPart(KeyLabels.translate("Ctrl", state.labelLanguage), null).takeIf { lArmed.ctrl || lName == "ctrl" },
                PreviewPart("Alt", null).takeIf { lArmed.alt || lName == "alt" },
                PreviewPart(null, metaIcon(keyboard)).takeIf { lArmed.meta || lName == "meta" })
        }
        lName == "space" && state.engine.hasImeSwitch() -> listOf(PreviewPart(state.imeSign, null))
        key.more.size == 1 && key.more[0].isSpecial ->
            listOf(PreviewPart(KeyLabels.translate(key.more[0].displayLabel(), state.labelLanguage), null))
        else -> return null
    }
    return KeyPreview(lParts, true, lName != "space", false, boundsOf(cell))
}

/** The key drawn, in the keyboard. */
private fun boundsOf(cell: KeyCellState): Rect {
    val lSize = cell.coordinates?.size ?: IntSize.Zero
    return Rect(cell.position, Size(lSize.width.toFloat(), lSize.height.toFloat()))
}

/** Command or Windows, as on the keyboard shown. */
private fun metaIcon(keyboard: KeyboardDef): String {
    for (lRow in keyboard.rows) {
        for (lKey in lRow) {
            if (lKey.special == "meta") {
                return KeyLabels.iconOf(lKey) ?: "meta_windows"
            }
        }
    }
    return "meta_windows"
}

/**
 * The bubble, above the keyboard, over its key's column: the host must not clip the keyboard. No
 * size of its own, so that it takes no touch and moves nothing.
 */
@Composable
internal fun KeyPreviewBubble(state: FuncboardState, text: KeyText, measurer: TextMeasurer) {
    val lLook = LocalFuncboardLook.current
    // Not the keys' own painters: each keeps an image of its icon, and drawn at two sizes in turn,
    // it left traces of the larger one on the keys.
    val lIcons = FUNCBOARD_ICONS.mapValues { rememberVectorPainter(it.value) }
    // What was to close it goes with the keyboard.
    DisposableEffect(state) {
        onDispose { state.preview = null }
    }
    Spacer(Modifier.drawBehind {
        state.preview?.let { drawPreview(it, lLook, text, measurer, lIcons) }
    })
}

/** A part measured: its width, and how to draw it from its left edge, centred on a line. */
private class PlacedPart(val width: Float, val layout: TextLayoutResult?, val icon: VectorPainter?, val shift: Float)

private fun DrawScope.drawPreview(preview: KeyPreview, look: FuncboardLook, text: KeyText,
                                  measurer: TextMeasurer, icons: Map<String, VectorPainter>) {
    val lKey = preview.key
    val lGap = look.keySpacing.toPx()
    val lCorner = look.cornerRadius.toPx()
    val lIconPx = text.px * PREVIEW_TEXT_SCALE
    val lWidth = if (text.letterWidth < WIDE_KEY.toPx()) text.letterWidth * PREVIEW_WIDTH_SCALE else text.letterWidth
    val lHeight = lKey.height * PREVIEW_HEIGHT_SCALE

    val lRoom = Size(lWidth * 0.9f, lHeight * 0.95f)
    fun placeText(part: String, circled: String?, word: Boolean): PlacedPart {
        val lBase = if (word) lIconPx * TEXT_LABEL_SCALE else lIconPx
        // several parts (Ctrl + Alt) widen the bubble instead
        val lPx = if (preview.parts.size > 1) lBase else fitLabel(part, lBase, false, lRoom)
        val lLayout = measure(measurer, part, TextStyle(fontSize = lPx.toSp(), fontFamily = look.fontFamily))
        val lAdvance = lLayout.multiParagraph.maxIntrinsicWidth
        return PlacedPart(lAdvance, lLayout, null, if (circled == null) 0f else markShift(part, circled, lPx, lAdvance))
    }
    val lParts = ArrayList<PlacedPart>()
    for (lPart in preview.parts) {
        if (lParts.isNotEmpty()) {
            lParts.add(placeText(" + ", null, true))
        }
        val lIcon = lPart.icon?.let { icons[it] }
        lParts.add(if (lIcon != null) PlacedPart(lIconPx, null, lIcon, 0f)
            else placeText(lPart.text ?: "", lPart.circled, preview.word))
    }
    val lContent = lParts.fold(0f) { sum, part -> sum + part.width }

    val lHeadWidth = max(lWidth, lContent + lGap * 2f)
    val lLeft = max(0f, min(lKey.center.x - lHeadWidth / 2f, text.keyboard.width - lHeadWidth))
    val lBottom = -lGap
    val lHead = Rect(lLeft, lBottom - lHeight, lLeft + lHeadWidth, lBottom)

    val lShape = Path().apply { addRoundRect(RoundRect(lHead, CornerRadius(lCorner))) }
    val lFill = if (preview.sentByLongPress) look.functions.longPressed else look.popup.key
    val lColor = if (preview.sentByLongPress) look.functions.longPressedContent else look.popup.keyContent
    val lBorder = look.popup.border
    val lBorderPx = if (lBorder == null) 0f else min(lBorder.width.toPx(), MAX_PREVIEW_BORDER.toPx())
    if (preview.tied) {
        val lLine = if (preview.sentByLongPress) SolidColor(lFill) else lBorder?.brush ?: SolidColor(look.popup.pressed)
        drawLine(lLine, Offset(lKey.center.x, lBottom), Offset(lKey.center.x, lKey.top), LINE_WIDTH.toPx(), alpha = LINE_ALPHA)
    }
    for (lStep in SHADOW_STEPS downTo 1) {
        drawPath(lShape, Color.Black, alpha = SHADOW_ALPHA,
            style = Stroke(lBorderPx + SHADOW_WIDTH.toPx() * 2f * lStep / SHADOW_STEPS))
    }
    drawPath(lShape, lFill)
    if (lBorder != null && lBorderPx > 0f) {
        drawPath(lShape, lBorder.brush, style = Stroke(lBorderPx))
    }

    val lAlpha = if (preview.dimmed) DIMMED_ALPHA else 1f
    var lX = lHead.center.x - lContent / 2f
    for (lPart in lParts) {
        if (lPart.layout != null) {
            drawText(lPart.layout, color = lColor, alpha = lAlpha,
                topLeft = Offset(lX + lPart.shift, lHead.center.y - lPart.layout.size.height / 2f))
        } else if (lPart.icon != null) {
            translate(lX, lHead.center.y - lIconPx / 2f) {
                with(lPart.icon) {
                    draw(Size(lIconPx, lIconPx), alpha = lAlpha, colorFilter = ColorFilter.tint(lColor))
                }
            }
        }
        lX += lPart.width
    }
}
