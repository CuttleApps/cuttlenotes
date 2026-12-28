package io.github.shoalapps.squill.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import io.github.shoalapps.squill.notes.Library

/** Something a link being typed could mean. [isNew] is a note that isn't written yet. */
internal data class LinkChoice(val name: String, val isNew: Boolean) {
    companion object {
        fun of(library: Library, typed: String, self: String): List<LinkChoice> {
            val found = library.linkChoices(typed, self).take(8).map { LinkChoice(it, false) }
            val name = typed.trim()
            return if (name.isEmpty() || found.any { it.name.equals(name, ignoreCase = true) }) found else found + LinkChoice(name, true)
        }
    }
}

/** Below the line being typed, or above it where there's no room. */
private class ByCursor(private val cursor: Rect) : PopupPositionProvider {
    override fun calculatePosition(anchorBounds: IntRect, windowSize: IntSize, layoutDirection: LayoutDirection, popupContentSize: IntSize): IntOffset {
        val x = (anchorBounds.left + cursor.left.toInt()).coerceAtMost(windowSize.width - popupContentSize.width).coerceAtLeast(0)
        val below = anchorBounds.top + cursor.bottom.toInt()
        val fits = below + popupContentSize.height <= windowSize.height
        return IntOffset(x, if (fits) below else (anchorBounds.top + cursor.top.toInt() - popupContentSize.height).coerceAtLeast(0))
    }
}

@Composable
internal fun LinkList(choices: List<LinkChoice>, picked: Int, cursor: Rect, onPick: (LinkChoice) -> Unit) {
    val c = MaterialTheme.colorScheme
    Popup(remember(cursor) { ByCursor(cursor) }) {
        Surface(shape = RoundedCornerShape(12.dp), color = c.surfaceContainerHigh, shadowElevation = 6.dp) {
            Column(Modifier.width(300.dp).padding(6.dp)) {
                choices.forEachIndexed { i, choice ->
                    Text(
                        if (choice.isNew) "New: ${choice.name}" else choice.name, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(8.dp)).background(if (i == picked) c.secondaryContainer else Color.Transparent)
                            .clickable { onPick(choice) }.semantics { contentDescription = "Link to ${choice.name}" }.padding(horizontal = 10.dp, vertical = 7.dp),
                    )
                }
            }
        }
    }
}

/** A folder in the list, with what can be done to it. */
@Composable
internal fun FolderRow(name: String, onOpen: () -> Unit, onRename: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    Row(Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable(onClick = onOpen).padding(start = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("▸ $name", Modifier.weight(1f), fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Box {
            TextButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "Options for $name" }) { Text("⋯") }
            DropdownMenu(menu, { menu = false }) {
                DropdownMenuItem({ Text("Rename") }, onClick = { menu = false; onRename() })
                DropdownMenuItem({ Text("Delete, with its notes") }, onClick = { menu = false; onDelete() })
            }
        }
    }
}

@Composable
internal fun FolderNameDialog(was: String, onDone: (String) -> Unit, onClose: () -> Unit) {
    var name by remember { mutableStateOf(was) }
    AlertDialog(
        onDismissRequest = onClose, title = { Text("Rename folder") },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, label = { Text("Name") }, modifier = Modifier.semantics { contentDescription = "Folder name" }) },
        confirmButton = { TextButton(enabled = name.isNotBlank() && name != was, onClick = { onDone(name) }) { Text("Rename") } },
        dismissButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}
