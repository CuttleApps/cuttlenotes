package io.github.shoalapps.squill.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isSelectable
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import androidx.compose.ui.test.runDesktopComposeUiTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalTestApi::class)
class SelectingTest {
    @get:Rule val dir = TemporaryFolder()

    @Test fun shiftSelectsEverythingBetween() {
        val order = listOf("a", "b", "c", "d")
        assertEquals(setOf("b", "c", "d"), between(order, "b", "d"))
        assertEquals(setOf("b", "c", "d"), between(order, "d", "b"))
        assertEquals(setOf("c"), between(order, null, "c"))
        assertEquals(setOf("c"), between(order, "gone", "c"))
        assertEquals(emptySet<String>(), between(order, "a", "gone"))
    }

    @Test fun deleteUndoAndMoveSeveral() = runDesktopComposeUiTest(1200, 1000) {
        val model = Model(dir.newFolder(), hosting = false)
        model.start()
        try {
            model.vault.createFolder("", "Work")
            listOf("Tea", "Milk", "Bread").forEach { model.vault.create("", it, "$it words") }
            model.reloadNow()
            setContent { App(model) }
            fun row(title: String) = onNode(hasText(title) and isSelectable())
            fun titles() = model.vault.notes().map { it.title }.toSet()

            onNodeWithText("Select").performClick()
            row("Tea").performClick()
            row("Milk").performClick()
            onNodeWithText("2 selected").assertExists()
            onNodeWithContentDescription("Delete selected").performClick()
            waitUntil(timeoutMillis = 5000) { titles() == setOf("Bread") }
            waitUntil(timeoutMillis = 5000) { onAllNodes(hasText("2 items moved to the trash")).fetchSemanticsNodes().isNotEmpty() }
            onNodeWithText("Undo").performClick()
            waitUntil(timeoutMillis = 5000) { titles() == setOf("Tea", "Milk", "Bread") && model.library.value.notes.size == 3 }

            onNodeWithText("Select").performClick()
            onNodeWithContentDescription("Select all").performClick()
            onNodeWithText("3 selected").assertExists()
            onNodeWithContentDescription("Move selected").performClick()
            onNodeWithText("Move 3 items to").assertExists()
            onNodeWithContentDescription("Move to Work").performClick()
            waitUntil(timeoutMillis = 5000) { model.vault.notes().all { it.folder == "Work" } }
            assertEquals(setOf("Tea words", "Milk words", "Bread words"), model.vault.notes().map { it.body.trim() }.toSet())
        } finally { model.stop() }
    }

    @Test fun wordsJustTypedMoveWithTheOpenNote() = runDesktopComposeUiTest(1200, 1000) {
        val model = Model(dir.newFolder(), hosting = false)
        model.start()
        try {
            model.vault.createFolder("", "Work")
            model.vault.create("", "Tea", "old words")
            model.reloadNow()
            setContent { App(model) }
            onNodeWithText("Tea").performClick()
            waitUntil(timeoutMillis = 5000) { onAllNodes(hasText("old words") and hasSetTextAction()).fetchSemanticsNodes().isNotEmpty() }
            onNode(hasText("old words") and hasSetTextAction()).performTextReplacement("new words")
            onNodeWithText("Select").performClick()
            onNode(hasText("Tea") and isSelectable()).performClick()
            onNodeWithContentDescription("Move selected").performClick()
            onNodeWithContentDescription("Move to Work").performClick()
            waitUntil(timeoutMillis = 5000) { model.vault.notes().singleOrNull()?.folder == "Work" }
            assertEquals("new words", model.vault.notes().single().body.trim())
        } finally { model.stop() }
    }
}
