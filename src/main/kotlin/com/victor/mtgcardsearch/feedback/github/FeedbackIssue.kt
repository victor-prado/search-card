package com.victor.mtgcardsearch.feedback.github

import com.victor.mtgcardsearch.feedback.service.FeedbackSubmitted
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter

/**
 * The GitHub issue for one feedback. What the person wrote goes in code blocks, so GitHub doesn't turn
 * it into mentions (@someone), references (#12) or markdown; the title has none of it.
 */
object FeedbackIssue {
    private val DATE = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm 'UTC'").withZone(ZoneOffset.UTC)

    fun title(feedback: FeedbackSubmitted): String = "Feedback ${feedback.id}"

    fun body(feedback: FeedbackSubmitted): String = buildString {
        appendLine("Enviado em ${DATE.format(feedback.createdAt)} pelo diálogo \"Dar feedback\" (id ${feedback.id} na tabela `feedback`).")
        section("Para que você usaria o Mana Bem?", feedback.usage, "_(em branco)_")
        section("Diga o que quiser", feedback.message, "_(em branco)_")
        section("Nome", feedback.name, "_(não deixou)_")
        if (feedback.name != null) {
            appendLine()
            appendLine("Para mostrar o nome nos agradecimentos da página Sobre (ver `docs/feedback.md`):")
            appendLine()
            appendLine("```sql")
            appendLine("UPDATE feedback SET thanks_approved = true WHERE id = ${feedback.id};")
            appendLine("```")
        }
    }

    private fun StringBuilder.section(heading: String, text: String?, empty: String) {
        appendLine()
        appendLine("### $heading")
        appendLine()
        if (text == null) {
            appendLine(empty)
            return
        }
        // A fence longer than any run of backticks in the text, so the text can't close it
        val longestRun = Regex("`+").findAll(text).maxOfOrNull { it.value.length } ?: 0
        val fence = "`".repeat(maxOf(3, longestRun + 1))
        appendLine("${fence}text")
        appendLine(text)
        appendLine(fence)
    }
}
