package io.github.shoalapps.squill.desktop

import androidx.compose.ui.test.ExperimentalTestApi
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.runDesktopComposeUiTest
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

@OptIn(ExperimentalTestApi::class)
class TemplatesPageTest {
    @get:Rule val dir = TemporaryFolder()

    @Test fun makeATemplateAndStartFromIt() = runDesktopComposeUiTest(1200, 1000) {
        val model = Model(dir.newFolder(), hosting = false)
        model.start()
        try {
            setContent { App(model) }
            onNodeWithContentDescription("Make something else").performClick()
            onNodeWithText("Note from a template").performClick()
            onNodeWithText("Make a first template").performClick()
            waitUntil(timeoutMillis = 5000) { model.library.value.notes.singleOrNull()?.note?.path == "Templates/Meeting.md" }
            onNodeWithContentDescription("Make something else").performClick()
            onNodeWithText("Note from a template").performClick()
            onNodeWithContentDescription("Start from Meeting").performClick()
            waitUntil(timeoutMillis = 5000) { model.library.value.notes.size == 2 }
            val made = model.vault.notes().single { it.folder.isEmpty() }
            assertTrue(made.title.startsWith("Meeting 20"))
            assertEquals("Date: " + made.title.removePrefix("Meeting "), made.body.lines().first())
        } finally { model.stop() }
    }
}
