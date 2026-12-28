package io.github.shoalapps.squill.notes

/**
 * A note as it looks while it's being written: tick boxes, headings and bold, without the Markdown behind them.
 * The text itself stays Markdown. This only says which characters to show differently, and keeps
 * the hidden ones whole when what's around them is typed over or deleted.
 */
class LiveText private constructor(val marks: List<Mark>, val styles: List<Style>) {
    enum class Look { HEADING1, HEADING2, HEADING3, BOLD, ITALIC, STRIKE, CODE, LINK, TAG, HIGHLIGHT, QUOTE, DONE, BOX, BULLET, MUTED }

    /** Characters shown as [show] instead, often nothing. [partner] is where the other half of a pair starts, or -1. */
    data class Mark(val start: Int, val end: Int, val show: String, val partner: Int = -1, val link: Boolean = false) {
        val opens get() = partner > start
        val closes get() = partner in 0..<start
        /** At the start of a line, as for a list or a heading. */
        val leads get() = partner < 0
    }

    data class Style(val look: Look, val start: Int, val end: Int)

    /** Where [offset] in the text is in what's shown. */
    fun shown(offset: Int): Int {
        var moved = 0
        for (m in marks) {
            if (offset >= m.end) moved += m.show.length - (m.end - m.start)
            else return if (offset > m.start) m.start + moved + minOf(offset - m.start, m.show.length) else offset + moved
        }
        return offset + moved
    }

    /** Where [offset] in what's shown is in the text. Beside something hidden, it's the side nearer the words. */
    fun source(offset: Int): Int {
        var moved = 0
        for (m in marks) {
            val at = m.start + moved
            if (offset < at || (offset == at && !m.leads)) return offset - moved
            if (offset < at + m.show.length || (offset == at && m.show.isEmpty())) return m.end
            moved += m.show.length - (m.end - m.start)
        }
        return offset - moved
    }

    /**
     * Where an arrow key should leave the cursor in [text], when it went from [from] to [to] without knowing what's hidden.
     * Every press moves past at least one thing that can be seen.
     */
    fun step(text: String, from: Int, to: Int): Int {
        fun rests(at: Int) = source(shown(at)) == at
        if (from == to || rests(to)) return to
        val way = if (to < from) -1 else 1
        var at = to
        while (at in 0..text.length) {
            val split = at in 1..<text.length && text[at].isLowSurrogate() && text[at - 1].isHighSurrogate()
            if (!split && rests(at) && shown(at) != shown(from)) return at
            at += way
        }
        return source(shown(to))
    }

    fun show(text: String): String {
        val out = StringBuilder(text.length)
        var at = 0
        marks.forEach { out.append(text, at, it.start).append(it.show); at = it.end }
        return out.append(text, at, text.length).toString()
    }

    companion object {
        const val OPEN_BOX = '☐'
        const val TICKED_BOX = '☑'
        /** Beyond this, typing quickly matters more than looks. */
        const val MAX = 60_000

        private val task = Regex("^(\\s*)([-*+] \\[([ xX])](?: |$))")
        private val bullet = Regex("^(\\s*)([-*+])(?= )")
        private val heading = Regex("^(#{1,6} +)")
        private val quote = Regex("^(> ?)")
        private val fence = Regex("^\\s*(```+|~~~+)")
        private val rule = Regex("^\\s*([-*_])(?:\\s*\\1){2,}\\s*$")
        private val code = Regex("(`)([^`]+)(`)")
        private val wiki = Regex("(!?\\[\\[(?:[^\\[\\]|]+\\|)?)([^\\[\\]|]+)(]])")
        private val web = Regex("(?<!!)(\\[)([^\\[\\]]+)(]\\([^()\\s]+\\))")
        private val tag = Regex("(?<![\\w#&/])#\\p{L}[\\p{L}\\p{N}_/-]*")
        // An opening mark has a word straight after it, so sums such as 2 * 3 * 4 are left alone.
        private val pairs = listOf(
            Look.BOLD to Regex("(?<![\\\\*])(\\*\\*)(?=[^\\s*])(.+?)(\\*\\*)(?!\\*)"),
            Look.BOLD to Regex("(?<![\\\\\\w])(__)(?=[^\\s_])(.+?)(__)(?!\\w)"),
            Look.STRIKE to Regex("(?<!\\\\)(~~)(?=[^\\s~])(.+?)(~~)"),
            Look.HIGHLIGHT to Regex("(?<!\\\\)(==)(?=[^\\s=])(.+?)(==)"),
            Look.ITALIC to Regex("(?<![\\\\*\\w])(\\*)(?=[^\\s*])([^*]+?)(\\*)(?![*\\w])"),
            Look.ITALIC to Regex("(?<![\\\\_\\w])(_)(?=[^\\s_])([^_]+?)(_)(?![_\\w])"),
        )
        private val emptyPairs = listOf("**" to "**", "~~" to "~~", "==" to "==", "[[" to "]]", "`" to "`", "*" to "*")

        /** [cursor] is where the next letter goes, so a pair just made by a button is hidden before anything is in it. */
        fun of(text: String, cursor: Int = -1): LiveText {
            if (text.length > MAX) return LiveText(emptyList(), emptyList())
            val marks = ArrayList<Mark>()
            val styles = ArrayList<Style>()
            var at = 0
            var fenced: String? = null
            for (raw in text.split('\n')) {
                val line = raw.removeSuffix("\r")
                val delimiter = fence.find(line)?.groupValues?.get(1)
                when {
                    fenced != null -> {
                        styles += Style(Look.CODE, at, at + line.length)
                        if (delimiter != null && delimiter.startsWith(fenced) && line.trim() == delimiter) fenced = null
                    }
                    delimiter != null -> { fenced = delimiter; styles += Style(Look.CODE, at, at + line.length) }
                    rule.matches(line) && cursor !in at + 1..at + line.length && !task.containsMatchIn(line) -> styles += Style(Look.MUTED, at, at + line.length)
                    else -> line(line, at, cursor, marks, styles)
                }
                at += raw.length + 1
            }
            marks.sortBy { it.start }
            return LiveText(marks, styles.filter { it.end > it.start })
        }

        private fun line(line: String, at: Int, cursor: Int, marks: MutableList<Mark>, styles: MutableList<Style>) {
            var from = 0
            task.find(line)?.let { m ->
                val g = m.groups[2]!!.range
                val done = m.groupValues[3] != " "
                from = g.last + 1
                marks += Mark(at + g.first, at + from, (if (done) "$TICKED_BOX" else "$OPEN_BOX") + " ")
                styles += Style(Look.BOX, at + g.first, at + from)
                if (done) styles += Style(Look.DONE, at + from, at + line.length)
            } ?: bullet.find(line)?.let { m ->
                val g = m.groups[2]!!.range
                from = g.last + 2
                marks += Mark(at + g.first, at + from, "• ")
                styles += Style(Look.BULLET, at + g.first, at + from)
            } ?: heading.find(line)?.let { m ->
                from = m.value.length
                marks += Mark(at, at + from, "")
                val look = when (m.value.trim().length) { 1 -> Look.HEADING1; 2 -> Look.HEADING2; else -> Look.HEADING3 }
                styles += Style(look, at + from, at + line.length)
            } ?: quote.find(line)?.let { m ->
                from = m.value.length
                marks += Mark(at, at + from, "│ ")
                styles += Style(Look.QUOTE, at, at + line.length)
            }
            val taken = BooleanArray(line.length)
            fun pair(m: MatchResult, look: Look, link: Boolean = false): Boolean {
                val open = m.groups[1]!!.range
                val close = m.groups[3]!!.range
                if (open.first < from || open.any { taken[it] } || close.any { taken[it] }) return false
                open.forEach { taken[it] = true }
                close.forEach { taken[it] = true }
                marks += Mark(at + open.first, at + open.last + 1, "", at + close.first, link)
                marks += Mark(at + close.first, at + close.last + 1, "", at + open.first, link)
                styles += Style(look, at + open.last + 1, at + close.first)
                return true
            }
            // Nothing inside code or a link's address means anything else.
            code.findAll(line).forEach { if (pair(it, Look.CODE)) it.range.forEach { i -> taken[i] = true } }
            wiki.findAll(line).forEach { if (pair(it, Look.LINK, link = true)) it.range.forEach { i -> taken[i] = true } }
            web.findAll(line).forEach { pair(it, Look.LINK, link = true) }
            val here = cursor - at
            if (here in from..line.length) emptyPairs.firstOrNull { (a, b) ->
                here >= from + a.length && line.startsWith(a, here - a.length) && line.startsWith(b, here) && (here - a.length until here + b.length).none { taken[it] } &&
                    // One star each side is only a pair when there aren't more of them.
                    (a.length > 1 || (line.getOrNull(here - 2) != a[0] && line.getOrNull(here + 1) != a[0]))
            }?.let { (a, b) ->
                (here - a.length until here + b.length).forEach { taken[it] = true }
                marks += Mark(at + here - a.length, at + here, "", at + here, a == "[[")
                marks += Mark(at + here, at + here + b.length, "", at + here - a.length, a == "[[")
            }
            pairs.forEach { (look, regex) -> regex.findAll(line).forEach { pair(it, look) } }
            tag.findAll(line).forEach { if (it.range.first >= from && it.range.none { i -> taken[i] }) styles += Style(Look.TAG, at + it.range.first, at + it.range.last + 1) }
        }

        private val onlyRead = Regex("(?m)!\\[|\\[\\[|]\\(|^\\s*(?:```|~~~)|^\\s*\\|.*\\|")

        /** Whether a note has pictures, tables, code or links, which are for looking at and tapping rather than writing in. */
        fun betterRead(text: String): Boolean = onlyRead.containsMatchIn(text)

        /**
         * What typing should have done, when it met something hidden: [before] and [after] are the text either side of it
         * and [cursor] is where it left the cursor. Null when it's right as it is.
         */
        fun mend(before: String, after: String, cursor: Int): Edit? {
            if (before.length > MAX || cursor !in 0..after.length) return null
            val grown = after.length - before.length
            if (grown > 0) {
                val from = cursor - grown
                if (from < 0 || !before.regionMatches(0, after, 0, from) || !before.regionMatches(from, after, cursor, after.length - cursor)) return null
                return typed(before, from, after.substring(from, cursor))
            }
            if (grown < 0) {
                val end = cursor - grown
                if (!before.regionMatches(0, after, 0, cursor) || !before.regionMatches(end, after, cursor, after.length - cursor)) return null
                return deleted(before, cursor, end)
            }
            return null
        }

        private fun typed(before: String, from: Int, words: String): Edit? {
            val live = of(before, from)
            var at = from
            if (words == "\n") {
                // Enter at the end of bold words comes after them, and at the start of a heading before it.
                var moved = true
                while (moved) {
                    val next = live.marks.firstOrNull { it.closes && it.start == at && it.partner + 2 <= at }
                    moved = next != null
                    if (next != null) at = next.end
                }
                live.marks.firstOrNull { it.leads && it.end == at && it.show.isEmpty() }?.takeIf { before.getOrNull(at).let { c -> c != null && c != '\n' } }?.let { at = it.start }
                when (val list = Formatting.continueList(before, at)) {
                    is Formatting.ListEnter.Continue -> return Edit(before.replaceRange(at, at, "\n" + list.mark), at + 1 + list.mark.length)
                    is Formatting.ListEnter.End -> return Edit(before.removeRange(list.lineStart, at), list.lineStart)
                    null -> {}
                }
            } else if ('\n' !in words) {
                // Before a tick box there's nothing to write in, so it goes after.
                live.marks.firstOrNull { it.leads && from >= it.start && from < it.end }?.let { at = it.end }
            }
            return if (at == from) null else Edit(before.replaceRange(at, at, words), at + words.length)
        }

        private fun deleted(before: String, start: Int, end: Int): Edit? {
            val live = of(before, end)
            val touched = live.marks.filter { it.start < end && it.end > start }
            // When two lines become one, what made the second a list or a heading would be left showing in the middle.
            val joined = if (start == 0 || before[start - 1] == '\n' || '\n' !in before.substring(start, end)) null
                else live.marks.firstOrNull { it.leads && it.start >= end && before.substring(end, it.start).isBlank() && '\n' !in before.substring(end, it.start) }
            if (touched.isEmpty() && joined == null) return null
            val one = end - start == 1
            val hit = touched.firstOrNull()
            if (hit != null && one && !hit.leads && !hit.link && end == hit.end) {
                val inside = if (hit.closes) hit.partner + (hit.end - hit.start) else -1
                if (hit.closes && inside == hit.start) return Edit(before.removeRange(hit.partner, hit.end), hit.partner)
                if (hit.opens && hit.partner == hit.end) return Edit(before.removeRange(hit.start, hit.end + (hit.end - hit.start)), hit.start)
                // Backspace beside something hidden is meant for the letter before it.
                val letter = hit.start
                if (letter > 0 && live.marks.none { it.start < letter && it.end >= letter }) {
                    val size = if (letter > 1 && before[letter - 1].isLowSurrogate() && before[letter - 2].isHighSurrogate()) 2 else 1
                    // The last letter takes its marks with it.
                    if (hit.closes && letter - size == inside) return Edit(before.removeRange(hit.partner, hit.end), hit.partner)
                    return Edit(before.removeRange(letter - size, letter), letter - size)
                }
                if (letter == 0) return Edit(before, hit.end)
            }
            // Otherwise a mark that's lost a part goes altogether, and so does its other half.
            val gone = BooleanArray(before.length)
            for (i in start until end) gone[i] = true
            if (joined != null) for (i in end until joined.end) gone[i] = true
            touched.forEach { m ->
                for (i in m.start until m.end) gone[i] = true
                live.marks.firstOrNull { it.start == m.partner }?.let { p -> for (i in p.start until p.end) gone[i] = true }
            }
            val text = buildString { before.forEachIndexed { i, c -> if (!gone[i]) append(c) } }
            val cursor = (0 until start).count { !gone[it] }
            return if (text.length == before.length - (end - start)) null else Edit(text, cursor)
        }

        /** Bold and the like from a button. At the end of bold words it stops them being bold any further. */
        fun wrap(e: Edit, before: String, after: String = before): Edit {
            if (e.start == e.end) {
                val live = of(e.text, e.start)
                live.marks.firstOrNull { it.closes && it.start == e.start && e.text.startsWith(after, it.start) && it.end - it.start == after.length }
                    ?.let { return if (it.partner + before.length == it.start) Formatting.wrap(e, before, after) else Edit(e.text, it.end) }
            }
            return Formatting.wrap(e, before, after)
        }
    }
}

private fun Edit(text: String, cursor: Int) = Edit(text, cursor, cursor)

/** What to call a note nobody has named. */
object NoteTitle {
    const val NONE = "Untitled"
    private val unnamed = Regex("$NONE(?: \\d+)?")
    fun isUnnamed(title: String) = unnamed.matches(title)

    /** The first words written, or null if there aren't any. */
    fun from(body: String): String? {
        val raw = body.split('\n')
        val line = WidgetLines.parse(body).firstOrNull { l -> raw[l.index].trimStart().let { !it.startsWith("![") && !it.startsWith("|") } && l.text.any { it.isLetterOrDigit() } } ?: return null
        val words = line.text.replace(Regex("[\\p{Cntrl}\\\\/:*?\"<>|#^\\[\\]]"), " ").replace(Regex("\\s+"), " ").trim().trimStart('.').trim()
        if (words.none { it.isLetterOrDigit() }) return null
        if (words.length <= LONG) return words
        val cut = words.take(LONG + 1)
        return (cut.substringBeforeLast(' ', "").takeIf { it.length >= LONG / 2 } ?: cut.take(if (cut[LONG - 1].isHighSurrogate()) LONG - 1 else LONG)).trim()
    }

    /** Whether there's nothing in a note but, at most, tick boxes and bullets waiting for words. */
    fun isEmpty(body: String): Boolean = body.lines().all { it.replace(Regex("^\\s*[-*+](?: \\[[ xX]])?\\s*$"), "").isBlank() }

    /** The start of a note for a list that already says its [title], so without saying it twice. */
    fun rest(excerpt: String, title: String): String = excerpt.trim().let { if (it == title || it.startsWith("$title\n")) it.removePrefix(title).trim() else it }

    private const val LONG = 40
}
