@file:OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)

package io.github.shoalapps.squill.notes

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
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.sp

/** Shows the note as it will look while it's being written. The Markdown behind it isn't changed. */
private class LiveLook(private val colours: LiveColours) : OutputTransformation {
    override fun TextFieldBuffer.transformOutput() {
        val text = asCharSequence().toString()
        val live = LiveText.of(text, if (selection.collapsed) selection.start else -1)
        live.marks.asReversed().forEach { replace(it.start, it.end, it.show) }
        live.styles.forEach { s ->
            val from = live.shown(s.start)
            val to = live.shown(s.end)
            if (to > from) addStyle(colours.of(s.look), from, to)
        }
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

/** Somewhere to write a note: what you see is what it means, and tick boxes tick. */
@Composable
fun LiveField(state: TextFieldState, label: String, modifier: Modifier = Modifier, textStyle: TextStyle = MaterialTheme.typography.bodyLarge) {
    val c = MaterialTheme.colorScheme
    val colours = remember(c) { LiveColours(c.primary, c.onSurfaceVariant, c.tertiaryContainer, c.onPrimary, c.outline) }
    val look = remember(colours) { LiveLook(colours) }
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
            .tickBoxes(colours, { layout?.invoke() }) { line ->
                val before = state.text.toString()
                val after = Markdown.toggleTask(before, line)
                before.indices.firstOrNull { before[it] != after[it] }?.let { at ->
                    state.edit {
                        val cursor = selection
                        replace(at, at + 1, after.substring(at, at + 1))
                        selection = cursor
                    }
                }
            }
            .semantics { contentDescription = label },
    )
}
