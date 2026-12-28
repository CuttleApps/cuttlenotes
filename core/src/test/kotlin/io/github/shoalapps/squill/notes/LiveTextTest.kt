package io.github.shoalapps.squill.notes

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class LiveTextTest {
    @get:Rule val temp = TemporaryFolder()

    private fun shown(text: String, cursor: Int = -1) = LiveText.of(text, cursor).show(text)

    /** Types [words] where the | is, and says what the text is then, with a | for the cursor. */
    private fun type(text: String, words: String): String {
        val at = text.indexOf('|')
        val before = text.removeRange(at, at + 1)
        val after = before.replaceRange(at, at, words)
        val e = LiveText.mend(before, after, at + words.length) ?: Edit(after, at + words.length, at + words.length)
        return e.text.replaceRange(e.start, e.start, "|")
    }

    private fun backspace(text: String, count: Int = 1): String {
        val at = text.indexOf('|')
        val before = text.removeRange(at, at + 1)
        val after = before.removeRange(at - count, at)
        val e = LiveText.mend(before, after, at - count) ?: Edit(after, at - count, at - count)
        return e.text.replaceRange(e.start, e.start, "|")
    }

    @Test fun marksAreShownAsWhatTheyMean() {
        assertEquals("☐ milk\n☑ eggs\n  ☐ brown", shown("- [ ] milk\n- [x] eggs\n  * [ ] brown"))
        assertEquals("☐ ", shown("- [ ] "))
        assertEquals("☐ ", shown("- [ ]"))
        assertEquals("Shopping\n• tea\n1. first\n│ said", shown("## Shopping\n- tea\n1. first\n> said"))
        assertEquals("a bold, slanted, gone and bright word", shown("a **bold**, *slanted*, ~~gone~~ and ==bright== word"))
        assertEquals("see Tea and that page", shown("see [[Drinks/Tea|Tea]] and [that page](https://example.com/a_b_c)"))
        assertEquals("both at once", shown("**both *at* once**"))
    }

    @Test fun whatIsNotAMarkIsLeftAlone() {
        for (same in listOf("2 * 3 * 4", "2 ** 3 ** 4", "snake_case_name", "a [ ] b", "[ ] loose", "-5 degrees", "#tag and #more", "---", "***", "a * b", "\\*not\\*", "x = [1][2]", "**", "```\n- [ ] code **here**\n```"))
            assertEquals(same, shown(same))
        assertEquals("a **b** c", shown("`a **b** c`"))
        assertEquals("line\r\n☐ milk\r", shown("line\r\n- [ ] milk\r"))
    }

    @Test fun anEmptyPairIsHiddenOnlyWhileItIsBeingTypedIn() {
        assertEquals("a ", shown("a ****", 4))
        assertEquals("", shown("**", 1))
        assertEquals("", shown("[[]]", 2))
        assertEquals("a ****", shown("a ****"))
        assertEquals("a ****", shown("a ****", 2))
    }

    @Test fun placesAgreeBothWays() {
        val text = "# Big\n- [ ] a **bold** one\n> *x*"
        val live = LiveText.of(text)
        val out = live.show(text)
        // There's no place in front of a box or inside it, so those come out after it.
        for (i in 0..out.length) assertEquals("at $i", when (i) { 4, 5 -> 6; 17, 18 -> 19; else -> i }, live.shown(live.source(i)))
        for (i in 0..text.length) assertTrue(live.shown(i) in 0..out.length)
        // Every letter that's shown is the letter that's meant.
        out.forEachIndexed { i, c -> if (c.isLetter()) assertEquals(c, out[live.shown(text.indices.first { live.shown(it) == i && text[it] == c })]) }
        live.styles.filter { it.look == LiveText.Look.BOLD }.single().let { assertEquals("bold", text.substring(it.start, it.end)) }
    }

    @Test fun enterGoesOnWithAListAndEndsIt() {
        assertEquals("- [ ] milk\n- [ ] |", type("- [ ] milk|", "\n"))
        assertEquals("- [x] milk\n- [ ] |", type("- [x] milk|", "\n"))
        assertEquals("- [ ] milk\n|", type("- [ ] milk\n- [ ] |", "\n"))
        assertEquals("- [ ] **milk**\n- [ ] |", type("- [ ] **milk|**", "\n"))
        assertEquals("**bold**\n|", type("**bold|**", "\n"))
        assertEquals("## Title\n|", type("## Title|", "\n"))
        assertEquals("\n|## Title", type("## |Title", "\n"))
    }

    @Test fun nothingIsTypedInFrontOfABox() {
        assertEquals("- [ ] x|milk", type("|- [ ] milk", "x"))
        assertEquals("a\n- x|b", type("a\n|- b", "x"))
        assertEquals("a\n|", type("a|", "\n"))
        assertEquals("ab|", type("a|", "b"))
    }

    @Test fun backspaceTakesAWholeMarkOrTheLetterBesideIt() {
        assertEquals("|milk", backspace("- [ ] |milk"))
        assertEquals("a\n|milk", backspace("a\n- [ ] |milk"))
        assertEquals("  |b", backspace("  - |b"))
        assertEquals("|Title", backspace("## |Title"))
        assertEquals("a **bol|**", backspace("a **bold**|"))
        assertEquals("a |", backspace("a **b**|"))
        assertEquals("a|**bold**", backspace("a **|bold**"))
        assertEquals("|", backspace("**|**"))
        assertEquals("see Tea|", backspace("see [[Tea]]|"))
        assertEquals("a **bol|**", backspace("a **bold|**"))
        // Half of something bold taken away leaves no loose stars.
        assertEquals("a bo|", backspace("a **bold**|", 4))
        assertEquals("ab|", backspace("abc|"))
        assertEquals("**a|**", backspace("**a😀**|"))
    }

    @Test fun theButtonStopsBoldAtItsEnd() {
        assertEquals(Edit("**bold**", 8, 8), LiveText.wrap(Edit("**bold**", 6, 6), "**"))
        assertEquals(Edit("****", 2, 2), LiveText.wrap(Edit("", 0, 0), "**"))
        assertEquals(Edit("", 0, 0), LiveText.wrap(Edit("****", 2, 2), "**"))
        assertEquals(Edit("a **b**", 4, 5).text, LiveText.wrap(Edit("a b", 2, 3), "**").text)
    }

    @Test fun aNoteWithPicturesOrLinksIsBetterRead() {
        assertFalse(LiveText.betterRead("# Shopping\n- [ ] milk\n**now**"))
        assertTrue(LiveText.betterRead("see [[Tea]]"))
        assertTrue(LiveText.betterRead("![[a.svg]]"))
        assertTrue(LiveText.betterRead("| a | b |"))
    }

    @Test fun titlesComeFromTheFirstWords() {
        assertEquals("Buy milk", NoteTitle.from("\n## Buy **milk**\nand eggs"))
        assertEquals("milk", NoteTitle.from("- [ ] milk"))
        assertEquals("Ask about 5 30 trains", NoteTitle.from("Ask about 5:30 trains?"))
        assertEquals(null, NoteTitle.from("- [ ] \n![[a.svg]]\n!!!"))
        assertTrue(NoteTitle.from("word ".repeat(40))!!.length <= 40)
        assertEquals(40, NoteTitle.from("a".repeat(90))!!.length)
        assertTrue(NoteTitle.isUnnamed("Untitled 12"))
        assertFalse(NoteTitle.isUnnamed("Untitled plans"))
    }

    @Test fun closingANoteNamesItAndLeavesOldOnesAlone() {
        val vault = Vault(File(temp.root, "notes"))
        val a = vault.create("", "Untitled").path
        vault.save(a, "Buy milk\nand eggs", false, null)
        assertEquals("Untitled.md", vault.finish(a, null, written = false, fresh = false))
        assertEquals("Buy milk.md", vault.finish(a, null, written = true, fresh = true))
        assertEquals("Buy milk and eggs".take(17), vault.read("Buy milk.md").body.replace('\n', ' '))
        assertEquals("Shop.md", vault.finish("Buy milk.md", " Shop ", written = false, fresh = false))
        assertEquals("Gone.md", vault.finish("Gone.md", "X", written = true, fresh = true))

        val old = vault.create("", "Untitled").path
        assertEquals("an empty note from before stays", old, vault.finish(old, null, written = true, fresh = false))
        assertNull(vault.finish(old, null, written = false, fresh = true))
        assertFalse(vault.exists(old))
        val list = vault.create("", "Untitled", "- [ ] ").path
        assertNull(vault.finish(list, null, written = true, fresh = true))
        val coloured = vault.create("", "Untitled").path
        vault.save(coloured, "", true, null)
        assertEquals(coloured, vault.finish(coloured, null, written = true, fresh = true))
        // Words that were there once may be wanted back.
        val emptied = vault.create("", "Untitled").path
        vault.save(emptied, "words", false, null)
        vault.save(emptied, "", false, null)
        assertEquals(emptied, vault.finish(emptied, null, written = true, fresh = true))
    }

    @Test fun arrowKeysNeverStopOnSomethingHidden() {
        val text = "a **b** c\n- [ ] milk\n# Top\n*x* 😀"
        val live = LiveText.of(text)
        fun walk(from: Int, way: Int): List<Int> {
            val seen = arrayListOf(from)
            while (true) {
                val at = seen.last()
                if (at + way !in 0..text.length) break
                val pair = if (way > 0) text[at].isHighSurrogate() else text[at - 1].isLowSurrogate()
                val to = live.step(text, at, at + if (pair) way * 2 else way)
                if (to == at) break
                seen += to
            }
            return seen
        }
        val right = walk(0, 1)
        assertEquals("each press shows", right.size, right.map(live::shown).toSet().size)
        assertEquals(text.length, right.last())
        val left = walk(text.length, -1)
        assertEquals(right, left.reversed())
        // From the start of the item to the end of the line above, not into the box.
        val milk = text.indexOf("milk")
        assertEquals(text.indexOf('\n'), live.step(text, milk, milk - 1))
        assertEquals("the very start is after a box", 6, LiveText.of("- [ ] a").step("- [ ] a", 7, 0))
    }

    @Test fun joiningTwoLinesLeavesNoMarksInTheMiddle() {
        fun without(before: String, start: Int, end: Int) = LiveText.mend(before, before.removeRange(start, end), start)?.let { it.text to it.start }
        assertEquals("milkeggs" to 4, without("milk\n- [ ] eggs", 4, 5))
        assertEquals("- [ ] milkeggs" to 10, without("- [ ] milk\n  - [x] eggs", 10, 11))
        assertEquals("miTop" to 2, without("milk\n# Top", 2, 5))
        assertNull("whole lines go as they are", without("milk\n- [ ] eggs", 0, 5))
        assertNull(without("milk\neggs", 4, 5))
    }

    @Test fun aListSaysANotesNameOnce() {
        assertEquals("Train at 9", NoteTitle.rest("Trip to Bath\nTrain at 9", "Trip to Bath"))
        assertEquals("", NoteTitle.rest("Milk", "Milk"))
        assertEquals("Milk and eggs", NoteTitle.rest("Milk and eggs", "Milk"))
    }
}
