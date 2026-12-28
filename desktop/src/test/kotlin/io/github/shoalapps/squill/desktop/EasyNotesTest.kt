package io.github.shoalapps.squill.desktop

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performMouseInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.click
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runDesktopComposeUiTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalTestApi::class)
class EasyNotesTest {
    @get:Rule val dir = TemporaryFolder()

    private fun app(block: ComposeUiTest.(Model) -> Unit) = runDesktopComposeUiTest(1200, 1000) {
        val model = Model(dir.newFolder(), hosting = false)
        model.start()
        try { block(model) } finally { model.stop() }
    }

    private fun ComposeUiTest.note() = onNodeWithContentDescription("Note")
    private fun ComposeUiTest.opened() = waitUntil(timeoutMillis = 5000) { onAllNodes(hasContentDescription("Note")).fetchSemanticsNodes().isNotEmpty() }
    /** What the note says on disk, once it says [words]. */
    private fun ComposeUiTest.saved(model: Model, path: String, words: String) {
        runCatching { waitUntil(timeoutMillis = 5000) { model.vault.exists(path) && model.vault.read(path).body == words } }
        assertEquals(words, model.vault.read(path).body)
    }

    @Test fun aChecklistIsWrittenTickedAndNamed() = app { model ->
        model.vault.create("", "Other", "plain words")
        model.reloadNow()
        setContent { App(model) }
        onNodeWithContentDescription("New checklist").performClick()
        opened()
        note().performTextInput("Milk")
        note().performKeyInput { pressKey(Key.Enter) }
        note().performTextInput("Eggs")
        saved(model, "Untitled.md", "- [ ] Milk\n- [ ] Eggs")
        onNode(hasContentDescription("Note") and hasText("☐ Milk\n☐ Eggs")).assertExists()
        // On the first line's box.
        note().performMouseInput { click(Offset(10f, 14f)) }
        saved(model, "Untitled.md", "- [x] Milk\n- [ ] Eggs")
        // Opening something else gives it a name, and nothing it says changes.
        onNodeWithText("Other").performClick()
        waitUntil(timeoutMillis = 5000) { model.library.value.notes.any { it.note.path == "Milk.md" } }
        assertEquals("- [x] Milk\n- [ ] Eggs", model.vault.read("Milk.md").body)
        assertTrue(!model.vault.exists("Untitled.md"))
    }

    @Test fun anEmptyNoteGoesButAnOldOneStays() = app { model ->
        model.vault.create("", "Untitled", "")
        model.vault.create("", "Other", "plain words")
        model.reloadNow()
        setContent { App(model, initialOpen = "Untitled.md") }
        opened()
        onNodeWithText("New note").performClick()
        waitUntil(timeoutMillis = 5000) { model.vault.exists("Untitled 2.md") && onAllNodes(hasContentDescription("Note")).fetchSemanticsNodes().isNotEmpty() }
        waitForIdle()
        onNodeWithText("Other").performClick()
        waitUntil(timeoutMillis = 5000) { !model.vault.exists("Untitled 2.md") }
        assertTrue("a note from before is left alone", model.vault.exists("Untitled.md"))
    }

    @Test fun boldAndHeadingsLookFinishedAndArrowsPassThem() = app { model ->
        val words = "# Trip\nTake the **red** bag"
        model.vault.create("", "Trip", words)
        model.reloadNow()
        setContent { App(model, initialOpen = "Trip.md") }
        opened()
        onNode(hasContentDescription("Note") and hasText("Trip\nTake the red bag")).assertExists()
        note().performClick()
        note().performKeyInput { keyDown(Key.CtrlLeft); pressKey(Key.MoveEnd); keyUp(Key.CtrlLeft) }
        // Back over " bag" and the "d", so past the hidden stars in one press.
        note().performKeyInput { repeat(5) { pressKey(Key.DirectionLeft) } }
        note().performTextInput("n")
        saved(model, "Trip.md", "# Trip\nTake the **rend** bag")
    }

    @Test fun deletingFromTheNoteCanBeUndone() = app { model ->
        model.vault.create("", "Keep", "words worth keeping")
        model.reloadNow()
        setContent { App(model, initialOpen = "Keep.md") }
        opened()
        onNodeWithContentDescription("More for this note").performClick()
        onNodeWithText("Delete").performClick()
        waitUntil(timeoutMillis = 5000) { onAllNodes(hasText("Undo")).fetchSemanticsNodes().isNotEmpty() }
        assertTrue(!model.vault.exists("Keep.md"))
        onNodeWithText("Undo").performClick()
        saved(model, "Keep.md", "words worth keeping")
    }
}
