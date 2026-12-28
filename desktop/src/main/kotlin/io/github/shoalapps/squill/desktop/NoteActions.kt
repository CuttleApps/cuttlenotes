package io.github.shoalapps.squill.desktop

import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Something to do beside a note's title. [on] is for the ways of looking at it, one of which is always chosen. */
internal class NoteAction(val label: String, val on: Boolean? = null, val run: () -> Unit)

/** What fits beside the title in [room], with the rest in a menu, so that the title can always be read. */
@Composable
internal fun NoteActions(room: Dp, views: List<NoteAction>, pin: NoteAction, others: List<NoteAction>) {
    val hidden = when {
        room >= 1000.dp -> emptyList()
        room >= 620.dp -> others
        else -> views + pin + others
    }
    var menu by remember { mutableStateOf(false) }
    (views + pin + others).filter { it !in hidden }.forEach { a ->
        if (a.on != null) FilterChip(a.on, a.run, label = { Text(a.label) }) else TextButton(onClick = a.run) { Text(a.label) }
    }
    if (hidden.isNotEmpty()) Box {
        TextButton(onClick = { menu = true }, modifier = Modifier.semantics { contentDescription = "More for this note" }) { Text("⋯") }
        DropdownMenu(menu, { menu = false }) {
            hidden.forEach { a -> DropdownMenuItem({ Text(if (a.on == true) "${a.label} ✓" else a.label) }, onClick = { menu = false; a.run() }) }
        }
    }
}
