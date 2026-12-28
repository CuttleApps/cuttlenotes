package io.github.shoalapps.squill.desktop

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import io.github.shoalapps.squill.notes.Edit
import io.github.shoalapps.squill.notes.Formatting
import io.github.shoalapps.squill.notes.LiveColours
import io.github.shoalapps.squill.notes.LiveText

/**
 * Shows a note as it will look while it's being written, and where the words being looked for are, with
 * the one you're at standing out. The Markdown behind it isn't changed.
 */
internal data class LiveLook(
    private val live: LiveText, private val colours: LiveColours, private val found: List<IntRange>, private val at: Int, private val some: Color, private val current: Color,
) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val shown = AnnotatedString.Builder(live.show(text.text))
        fun style(look: SpanStyle, start: Int, end: Int) {
            val from = live.shown(start)
            val to = live.shown(end)
            if (to > from) shown.addStyle(look, from, to)
        }
        live.styles.forEach { style(colours.of(it.look), it.start, it.end) }
        found.forEachIndexed { i, m -> if (m.last < text.length) style(SpanStyle(background = if (i == at) current else some), m.first, m.last + 1) }
        return TransformedText(shown.toAnnotatedString(), object : OffsetMapping {
            override fun originalToTransformed(offset: Int) = live.shown(offset)
            override fun transformedToOriginal(offset: Int) = live.source(offset)
        })
    }

    companion object {
        /** What typing or moving the cursor should leave, when it met something hidden. */
        fun after(old: TextFieldValue, new: TextFieldValue): TextFieldValue {
            if (new.text != old.text) {
                val e = (if (new.selection.collapsed) LiveText.mend(old.text, new.text, new.selection.start) else null) ?: return new
                return TextFieldValue(e.text, TextRange(e.start))
            }
            if (new.selection == old.selection) return new
            val end = LiveText.of(new.text).step(new.text, old.selection.end, new.selection.end)
            return new.copy(selection = TextRange(if (new.selection.collapsed) end else new.selection.start, end))
        }
    }
}

/** The few things most notes need. The rest have keys, or can be typed. */
@Composable
internal fun FormatBar(format: ((Edit) -> Edit) -> Unit) = Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()).padding(horizontal = 8.dp)) {
    @Composable fun button(label: String, change: (Edit) -> Edit) = TextButton(onClick = { format(change) }, contentPadding = PaddingValues(horizontal = 10.dp)) { Text(label, maxLines = 1) }
    button("Tick box") { Formatting.linePrefix(it, "- [ ] ") }
    button("Bullet") { Formatting.linePrefix(it, "- ") }
    button("Heading") { Formatting.linePrefix(it, "## ") }
    button("Bold") { LiveText.wrap(it, "**") }
    button("Italic") { LiveText.wrap(it, "*") }
}

/** Everything else that can be made or brought in, beside the buttons for a note and a checklist. */
@Composable
internal fun MoreToMake(onFolder: () -> Unit, onTemplate: () -> Unit, onImport: () -> Unit) = Box {
    var menu by remember { mutableStateOf(false) }
    TextButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Make something else" }) { Text("⋯") }
    DropdownMenu(menu, { menu = false }) {
        DropdownMenuItem({ Text("New folder") }, onClick = { menu = false; onFolder() })
        DropdownMenuItem({ Text("Note from a template") }, onClick = { menu = false; onTemplate() })
        DropdownMenuItem({ Text("Import a file") }, onClick = { menu = false; onImport() })
    }
}
