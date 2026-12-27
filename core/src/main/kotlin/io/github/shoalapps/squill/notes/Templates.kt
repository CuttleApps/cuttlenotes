package io.github.shoalapps.squill.notes

import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.util.Locale

/** Notes to start other notes from. They're ordinary notes that happen to be in one folder. */
object Templates {
    const val FOLDER = "Templates"
    /** The template each new day's note starts from, if there is one. */
    const val TODAY = "$FOLDER/Today.md"
    const val STARTER = "Date: {{date}}\n\n## Talked about\n\n- \n\n## To do\n\n- [ ] "

    private val blank = Regex("""\{\{\s*(date|time|day|title)\s*\}\}""", RegexOption.IGNORE_CASE)

    fun holds(folder: String) = folder == FOLDER || folder.startsWith("$FOLDER/")

    /** Fills in the blanks. Anything else in double braces is left as it is. */
    fun fill(body: String, title: String, now: LocalDateTime): String = blank.replace(body) {
        when (it.groupValues[1].lowercase()) {
            "date" -> now.toLocalDate().toString()
            "time" -> now.format(DateTimeFormatter.ofPattern("HH:mm", Locale.UK))
            "day" -> now.dayOfWeek.getDisplayName(TextStyle.FULL, Locale.UK)
            else -> title
        }
    }
}

/** Every template, by name. */
val Library.templates: List<NoteInfo> get() = notes.filter { Templates.holds(it.note.folder) }.sortedBy { it.note.title.lowercase() }

/**
 * A new note from a template, in its colour. The date goes in the name, as a second note called the same as the template
 * would leave a link to either one unclear.
 */
fun Vault.createFrom(template: String, folder: String, now: LocalDateTime = LocalDateTime.now()): Note {
    val from = read(template)
    // One made while looking at the templates would turn into another template.
    val note = create(if (Templates.holds(folder)) "" else folder, "${from.title} ${now.toLocalDate()}")
    return save(note.path, Templates.fill(from.body, note.title, now), false, from.colour)
}

/** The note for a day, made if it isn't there yet, from the Today template if there is one. */
fun Vault.dayNote(folder: String, now: LocalDateTime = LocalDateTime.now()): Note {
    val name = now.toLocalDate().toString()
    if (exists("$folder/$name.md")) return read("$folder/$name.md")
    // A template that can't be read shouldn't keep today's note from opening.
    val template = if (exists(Templates.TODAY)) runCatching { read(Templates.TODAY) }.getOrNull() else null
    val note = create(folder, name, template?.let { Templates.fill(it.body, name, now) }.orEmpty())
    return if (template?.colour == null) note else save(note.path, note.body, false, template.colour)
}
