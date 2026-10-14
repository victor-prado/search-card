package com.victor.mtgcardsearch.feedback.github

import com.victor.mtgcardsearch.feedback.service.FeedbackSubmitted
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.Instant

class FeedbackIssueTests {
    private val at = Instant.parse("2026-10-14T12:34:56Z")

    @Test
    fun `the title has nothing the person wrote`() {
        assertThat(FeedbackIssue.title(FeedbackSubmitted(12, "@alguem #3", null, "Ana", at))).isEqualTo("Feedback 12")
    }

    @Test
    fun `each answer goes in a code block, with the SQL to approve the name`() {
        val body = FeedbackIssue.body(FeedbackSubmitted(12, "ver preços", "Oi @victor, veja #3", "Ana", at))

        assertThat(body).isEqualTo(
            """
            |Enviado em 2026-10-14 12:34 UTC pelo diálogo "Dar feedback" (id 12 na tabela `feedback`).
            |
            |### Para que você usaria o Mana Bem?
            |
            |```text
            |ver preços
            |```
            |
            |### Diga o que quiser
            |
            |```text
            |Oi @victor, veja #3
            |```
            |
            |### Nome
            |
            |```text
            |Ana
            |```
            |
            |Para mostrar o nome nos agradecimentos da página Sobre (ver `docs/feedback.md`):
            |
            |```sql
            |UPDATE feedback SET thanks_approved = true WHERE id = 12;
            |```
            |
            """.trimMargin(),
        )
    }

    @Test
    fun `missing answers say so, and without a name there is nothing to approve`() {
        val body = FeedbackIssue.body(FeedbackSubmitted(5, null, "só isso", null, at))

        assertThat(body).contains("### Para que você usaria o Mana Bem?\n\n_(em branco)_\n")
        assertThat(body).contains("### Nome\n\n_(não deixou)_\n")
        assertThat(body).doesNotContain("UPDATE")
    }

    @Test
    fun `backticks in the text can't close the code block`() {
        val body = FeedbackIssue.body(FeedbackSubmitted(5, null, "```\n@todos ````", null, at))

        assertThat(body).contains("`````text\n```\n@todos ````\n`````\n")
    }
}
