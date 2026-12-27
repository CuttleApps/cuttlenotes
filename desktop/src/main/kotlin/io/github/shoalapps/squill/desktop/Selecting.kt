package io.github.shoalapps.squill.desktop

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerKeyboardModifiers
import androidx.compose.ui.input.pointer.isCtrlPressed
import androidx.compose.ui.input.pointer.isMetaPressed
import androidx.compose.ui.input.pointer.isShiftPressed
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp

/** Which keys were down at the last click. A list row only hears that it was clicked. */
internal class ClickKeys { var more = false; var range = false }

/** Notes the keys before the row underneath gets the click. */
internal fun Modifier.watchKeys(keys: ClickKeys): Modifier = pointerInput(keys) {
    awaitPointerEventScope {
        while (true) {
            val held: PointerKeyboardModifiers = awaitPointerEvent(PointerEventPass.Initial).keyboardModifiers
            keys.more = if (mac) held.isMetaPressed else held.isCtrlPressed
            keys.range = held.isShiftPressed
        }
    }
}

/** Everything from one item to another as the list shows them, whichever comes first. */
internal fun between(order: List<String>, from: String?, to: String): Set<String> {
    val end = order.indexOf(to)
    val start = order.indexOf(from).takeIf { it >= 0 } ?: end
    return if (end < 0) emptySet() else order.subList(minOf(start, end), maxOf(start, end) + 1).toSet()
}

/** What can be done to everything selected, above the list. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SelectionBar(count: Int, all: Boolean, pin: Boolean?, onAll: () -> Unit, onMove: () -> Unit, onPin: () -> Unit, onDelete: () -> Unit, onDone: () -> Unit) {
    val c = MaterialTheme.colorScheme
    Surface(color = c.secondaryContainer, shape = RoundedCornerShape(16.dp), modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(horizontal = 6.dp, vertical = 8.dp)) {
            Text(if (count == 0) "Click what you want to select" else "$count selected", style = MaterialTheme.typography.titleMedium, modifier = Modifier.padding(horizontal = 12.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                @Composable
                fun Act(label: String, says: String = label, onClick: () -> Unit) =
                    TextButton(onClick = onClick, modifier = Modifier.semantics { contentDescription = says }) { Text(label) }
                Act(if (all) "None" else "All", if (all) "Select none" else "Select all", onAll)
                if (count > 0) {
                    Act("Move", "Move selected", onMove)
                    // Only notes can be pinned.
                    if (pin != null) Act(if (pin) "Pin" else "Unpin", if (pin) "Pin selected" else "Unpin selected", onPin)
                    Act("Delete", "Delete selected", onDelete)
                }
                Act("Done", "Stop selecting", onDone)
            }
        }
    }
}

/** Every folder, to pick where the selected items go. */
@Composable
internal fun MoveDialog(count: Int, folders: List<String>, onPick: (String) -> Unit, onClose: () -> Unit) {
    AlertDialog(
        onDismissRequest = onClose, title = { Text(if (count == 1) "Move 1 item to" else "Move $count items to") },
        text = {
            LazyColumn(Modifier.widthIn(min = 320.dp).heightIn(max = 420.dp)) {
                items(listOf("") + folders.sorted()) { f ->
                    Text(f.ifEmpty { "No folder" }, Modifier.fillMaxWidth().clip(RoundedCornerShape(10.dp)).clickable { onPick(f) }.semantics { contentDescription = if (f.isEmpty()) "Move out of folders" else "Move to $f" }.padding(12.dp))
                }
            }
        },
        confirmButton = { TextButton(onClick = onClose) { Text("Cancel") } },
    )
}
