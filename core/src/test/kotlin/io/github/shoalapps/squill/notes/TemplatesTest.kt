package io.github.shoalapps.squill.notes

import java.time.LocalDateTime
import org.junit.Assert.*
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class TemplatesTest {
    @get:Rule val dir = TemporaryFolder()
    private val now = LocalDateTime.of(2026, 12, 27, 9, 5)
    private val vault by lazy { Vault(dir.newFolder()) }

    @Test fun blanksAreFilledAndTheRestIsLeft() {
        assertEquals("Tea \$1 on Sunday 2026-12-27 at 09:05, {{else}} {date}", Templates.fill("{{title}} on {{ Day }} {{date}} at {{time}}, {{else}} {date}", "Tea \$1", now))
    }

    @Test fun aNoteStartsFromATemplateAndLeavesItAlone() {
        val template = vault.create("Templates", "Meeting", "# {{title}}\n{{date}}")
        vault.save(template.path, template.body, true, "teal")
        val note = vault.createFrom(template.path, "Work", now)
        assertEquals("Work/Meeting 2026-12-27.md", note.path)
        assertEquals("# Meeting 2026-12-27\n2026-12-27", note.body)
        assertEquals("teal", note.colour)
        assertFalse(note.pinned)
        val second = vault.createFrom(template.path, "Work", now)
        assertEquals("Work/Meeting 2026-12-27 2.md", second.path)
        assertTrue(second.body.startsWith("# Meeting 2026-12-27 2"))
        assertEquals("# {{title}}\n{{date}}", vault.read(template.path).body)
    }

    @Test fun aNoteMadeAmongTheTemplatesIsNotOne() {
        val template = vault.create("Templates/Work", "Meeting", "x")
        assertEquals("", vault.createFrom(template.path, "Templates/Work", now).folder)
        assertEquals("Templates2/Meeting 2026-12-27.md", vault.createFrom(template.path, "Templates2", now).path)
    }

    @Test fun todayStartsFromItsTemplateOnlyOnce() {
        vault.create("Templates", "Today", "# {{day}}")
        val note = vault.dayNote("Daily", now)
        assertEquals("Daily/2026-12-27.md", note.path)
        assertEquals("# Sunday", note.body)
        vault.save(note.path, "my own words", false, null)
        assertEquals("my own words", vault.dayNote("Daily", now).body)
    }

    @Test fun todayIsBlankWithoutATemplate() = assertEquals("", vault.dayNote("Daily", now).body)
}
