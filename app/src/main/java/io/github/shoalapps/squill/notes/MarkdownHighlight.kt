@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.shoalapps.squill.notes

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.waitForUpOrCancellation
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldBuffer
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shows the note as it will look while it's being written. The Markdown behind it isn't changed. */
private class LiveLook(private val accent: Color, private val muted: Color, private val bright: Color) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val text = asCharSequence().toString()
        val live = LiveText.of(text, if (selection.collapsed) selection.start else -1)
        live.marks.asReversed().forEach { replace(it.start, it.end, it.show) }
        live.styles.forEach { s ->
            val from = live.shown(s.start)
            val to = live.shown(s.end)
            if (to > from) addStyle(style(s.look), from, to)
        }
    }

    private fun style(look: LiveText.Look): SpanStyle = when (look) {
        LiveText.Look.HEADING1 -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 26.sp)
        LiveText.Look.HEADING2 -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 22.sp)
        LiveText.Look.HEADING3 -> SpanStyle(fontWeight = FontWeight.Bold, fontSize = 19.sp)
        LiveText.Look.BOLD -> SpanStyle(fontWeight = FontWeight.Bold)
        LiveText.Look.ITALIC, LiveText.Look.QUOTE -> SpanStyle(fontStyle = FontStyle.Italic)
        LiveText.Look.STRIKE -> SpanStyle(textDecoration = TextDecoration.LineThrough)
        LiveText.Look.CODE -> SpanStyle(fontFamily = FontFamily.Monospace, color = accent)
        LiveText.Look.LINK, LiveText.Look.TAG, LiveText.Look.BULLET -> SpanStyle(color = accent)
        LiveText.Look.HIGHLIGHT -> SpanStyle(background = bright)
        LiveText.Look.DONE -> SpanStyle(textDecoration = TextDecoration.LineThrough, color = muted)
        // The box itself is drawn, as fonts have very different ones.
        LiveText.Look.BOX -> SpanStyle(fontSize = 24.sp, color = Color.Transparent)
        LiveText.Look.MUTED -> SpanStyle(color = muted)
    }
}

/** Keeps the hidden marks whole, and carries a list on to the next line. */
private object LiveTyping : InputTransformation {
    override fun TextFieldBuffer.transformInput() {
        if (!selection.collapsed) return
        val now = asCharSequence().toString()
        val e = LiveText.mend(originalText.toString(), now, selection.start) ?: return
        val same = now.commonPrefixWith(e.text).length
        val tail = now.substring(same).commonSuffixWith(e.text.substring(same)).length
        if (now.length > same + tail || e.text.length > same + tail) replace(same, now.length - tail, e.text.substring(same, e.text.length - tail))
        selection = TextRange(e.start)
    }
}

private fun isBox(c: Char) = c == LiveText.OPEN_BOX || c == LiveText.TICKED_BOX

/** Where the box on the line starting at [start] is, if it has one. */
private fun TextLayoutResult.box(start: Int, side: Float): Pair<Rect, Boolean>? {
    val text = layoutInput.text
    var i = start
    while (i < text.length && (text[i] == ' ' || text[i] == '\t')) i++
    if (i >= text.length || !isBox(text[i])) return null
    val line = getLineForOffset(i)
    // Level with the middle of the small letters beside it.
    val middle = getLineBaseline(line) - side * .27f
    return Rect(Offset(getHorizontalPosition(i, true), middle - side / 2), Size(side, side)) to (text[i] == LiveText.TICKED_BOX)
}

/** Somewhere to write a note: what you see is what it means, and tick boxes tick. */
@Composable
fun LiveField(state: TextFieldState, label: String, modifier: Modifier = Modifier, textStyle: TextStyle = MaterialTheme.typography.bodyLarge) {
    val c = MaterialTheme.colorScheme
    val look = remember(c.primary, c.onSurfaceVariant, c.tertiaryContainer) { LiveLook(c.primary, c.onSurfaceVariant, c.tertiaryContainer) }
    var layout by remember { mutableStateOf<(() -> TextLayoutResult?)?>(null) }
    BasicTextField(
        state = state,
        inputTransformation = LiveTyping,
        outputTransformation = look,
        lineLimits = TextFieldLineLimits.MultiLine(),
        textStyle = textStyle.copy(color = c.onSurface, fontFamily = FontFamily.Default, lineHeight = 28.sp),
        cursorBrush = SolidColor(c.primary),
        onTextLayout = { layout = it },
        modifier = modifier
            .pointerInput(state) {
                awaitEachGesture {
                    val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
                    val l = layout?.invoke() ?: return@awaitEachGesture
                    val line = boxedLine(l, down.position, 20.dp.toPx(), 12.dp.toPx()) ?: return@awaitEachGesture
                    // Kept from the text, so ticking doesn't move the cursor or bring up the keyboard.
                    down.consume()
                    val up = waitForUpOrCancellation(PointerEventPass.Initial) ?: return@awaitEachGesture
                    up.consume()
                    val before = state.text.toString()
                    val after = Markdown.toggleTask(before, line)
                    val at = before.indices.firstOrNull { before[it] != after[it] } ?: return@awaitEachGesture
                    state.edit {
                        val cursor = selection
                        replace(at, at + 1, after.substring(at, at + 1))
                        selection = cursor
                    }
                }
            }
            .drawBehind {
                val l = layout?.invoke() ?: return@drawBehind
                val text = l.layoutInput.text
                var start = 0
                while (start <= text.length) {
                    l.box(start, 20.dp.toPx())?.let { (r, ticked) ->
                        val round = CornerRadius(5.dp.toPx())
                        if (ticked) {
                            drawRoundRect(c.primary, r.topLeft, r.size, round)
                            val tick = Path().apply {
                                moveTo(r.left + r.width * .24f, r.top + r.height * .52f)
                                lineTo(r.left + r.width * .43f, r.top + r.height * .70f)
                                lineTo(r.left + r.width * .77f, r.top + r.height * .32f)
                            }
                            drawPath(tick, c.onPrimary, style = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round))
                        } else drawRoundRect(c.outline, r.topLeft + Offset(1.dp.toPx(), 1.dp.toPx()), Size(r.width - 2.dp.toPx(), r.height - 2.dp.toPx()), round, style = Stroke(2.dp.toPx()))
                    }
                    val next = text.indexOf('\n', start)
                    if (next < 0) break
                    start = next + 1
                }
            }
            .semantics { contentDescription = label },
    )
}

/** Which line of the note has its box at [at], counting a little room around it. */
private fun boxedLine(l: TextLayoutResult, at: Offset, side: Float, room: Float): Int? {
    val line = l.getLineForVerticalPosition(at.y)
    val start = l.getLineStart(line)
    val text = l.layoutInput.text
    if (at.y > l.getLineBottom(line) || (start > 0 && text[start - 1] != '\n')) return null
    val (box, _) = l.box(start, side) ?: return null
    if (at.x < box.left - room || at.x > box.right + room) return null
    return (0 until start).count { text[it] == '\n' }
}
