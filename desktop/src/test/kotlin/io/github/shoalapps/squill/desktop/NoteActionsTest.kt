package io.github.shoalapps.squill.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.assertWidthIsAtLeast
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalTestApi::class)
class NoteActionsTest {
    @get:Rule val dir = TemporaryFolder()

    private fun titleHasRoom(width: Int, more: Boolean) = runDesktopComposeUiTest(width, 800) {
        val model = Model(dir.newFolder(), hosting = false)
        model.start()
        try {
            model.vault.create("", "A fairly long title", "words")
            model.reloadNow()
            setContent { App(model, initialOpen = "A fairly long title.md") }
            onNode(hasText("A fairly long title") and hasSetTextAction()).assertWidthIsAtLeast(220.dp)
            if (more) onNodeWithContentDescription("More for this note").performClick()
            onNodeWithText("Delete").performClick()
            waitUntil(timeoutMillis = 5000) { model.vault.notes().isEmpty() }
        } finally { model.stop() }
    }

    @Test fun inASmallWindow() = titleHasRoom(800, more = true)
    @Test fun inAMiddlingWindow() = titleHasRoom(1200, more = true)
    @Test fun inAWideWindow() = titleHasRoom(1700, more = false)
}
