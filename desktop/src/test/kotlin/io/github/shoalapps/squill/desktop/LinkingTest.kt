package io.github.shoalapps.squill.desktop

import androidx.compose.ui.input.key.Key
import androidx.compose.ui.test.ComposeUiTest
import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performKeyInput
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.pressKey
import androidx.compose.ui.test.runDesktopComposeUiTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalTestApi::class)
class LinkingTest {
    @get:Rule val dir = TemporaryFolder()

    private fun ComposeUiTest.writing(words: String): SemanticsNodeInteraction {
        waitUntil(timeoutMillis = 5000) { onAllNodes(hasText(words, substring = true) and hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
        return onNode(hasText(words, substring = true) and hasSetTextAction())
    }

    @Test fun aLinkFinishesItself() = runDesktopComposeUiTest(1200, 1000) {
        val model = Model(dir.newFolder(), hosting = false)
        model.start()
        try {
            model.vault.create("", "Tea", "about: ")
            listOf("Boats", "Old boats").forEach { model.vault.create("", it, "x") }
            model.reloadNow()
            setContent { App(model, initialOpen = "Tea.md") }
            writing("about").performClick()
            writing("about").performTextReplacement("about: [[bo")
            waitUntil(timeoutMillis = 5000) { onAllNodes(hasContentDescription("Link to Old boats")).fetchSemanticsNodes().isNotEmpty() }
            writing("about").performKeyInput { pressKey(Key.DirectionDown); pressKey(Key.Enter) }
            waitUntil(timeoutMillis = 5000) { model.vault.read("Tea.md").body == "about: [[Old boats]]" }
            onNodeWithContentDescription("Link to Boats").assertDoesNotExist()
            writing("about").performTextInput(" [[")
            onNodeWithContentDescription("Link to Boats").performClick()
            waitUntil(timeoutMillis = 5000) { model.vault.read("Tea.md").body == "about: [[Old boats]] [[Boats]]" }
        } finally { model.stop() }
    }

    @Test fun aFolderIsRenamedDeletedAndPutBack() = runDesktopComposeUiTest(1200, 1000) {
        val model = Model(dir.newFolder(), hosting = false)
        model.start()
        try {
            model.vault.create("Work", "Tea", "old words")
            model.vault.create("", "Index", "[[Work/Tea]]")
            model.reloadNow()
            setContent { App(model, initialOpen = "Work/Tea.md") }
            writing("old words").performTextReplacement("new words")
            onNodeWithContentDescription("Options for Work").performClick()
            onNodeWithText("Rename").performClick()
            onNodeWithContentDescription("Folder name").performTextReplacement("Jobs")
            onNodeWithText("Rename").performClick()
            // The library is read again once everything is done, links included.
            waitUntil(timeoutMillis = 5000) { model.library.value.notes.any { it.note.path == "Jobs/Tea.md" } }
            assertEquals("new words", model.vault.read("Jobs/Tea.md").body)
            assertEquals("[[Jobs/Tea]]", model.vault.read("Index.md").body)
            // The open note is still open, from its new place.
            writing("new words").assertExists()

            onNodeWithContentDescription("Options for Jobs").performClick()
            onNodeWithText("Delete, with its notes").performClick()
            waitUntil(timeoutMillis = 5000) { !model.vault.exists("Jobs/Tea.md") }
            waitUntil(timeoutMillis = 5000) { onAllNodes(hasText("Undo")).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Undo").performClick()
            // The library is read again once everything is done, links included.
            waitUntil(timeoutMillis = 5000) { model.library.value.notes.any { it.note.path == "Jobs/Tea.md" } }
            assertEquals("new words", model.vault.read("Jobs/Tea.md").body)
        } finally { model.stop() }
    }
}
