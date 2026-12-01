package com.victor.mtgcardsearch.usage.service

import com.victor.mtgcardsearch.usage.repository.EventCount
import com.victor.mtgcardsearch.usage.repository.ZeroResultCount
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import java.time.LocalDate

class WeeklyReportTests {
    private val report = WeeklyReport(
        week = LocalDate.of(2026, 10, 12),
        daily = mapOf(
            "visit.week_first" to 120, "visit.week_returning" to 45, "visit.first_ever" to 50, "visit.daily" to 300,
            "search.name" to 400, "search.name.empty" to 40, "search.text" to 50, "search.text.empty" to 10,
            "autocomplete" to 900, "autocomplete.matched_pt" to 90, "detail.views" to 350,
        ),
        previousDaily = mapOf("visit.week_first" to 100),
        events = listOf(
            EventCount("search_outcome", mapOf("outcome" to "clicked", "position" to "1", "mode" to "name"), 60),
            EventCount("search_outcome", mapOf("outcome" to "clicked", "position" to "2-5", "mode" to "name"), 20),
            EventCount("search_outcome", mapOf("outcome" to "refined", "mode" to "name"), 15),
            EventCount("search_outcome", mapOf("outcome" to "abandoned", "mode" to "text"), 5),
            EventCount("search_entry", mapOf("via" to "suggestion", "suggestion_position" to "1"), 30),
            EventCount("search_entry", mapOf("via" to "enter"), 10),
            EventCount("filter_used", mapOf("filter" to "format", "result" to "some"), 9),
            EventCount("filter_used", mapOf("filter" to "format", "result" to "none"), 1),
            EventCount("client", mapOf("device" to "phone", "display" to "browser"), 90),
            EventCount("client", mapOf("device" to "desktop", "display" to "standalone"), 10),
            EventCount("api_error", mapOf("endpoint" to "search", "kind" to "5xx"), 2),
            EventCount("detail_lang_pt", emptyMap(), 25),
            EventCount("price_link", emptyMap(), 4),
            EventCount("rulings_more", emptyMap(), 3),
            EventCount("advanced_filters_open", emptyMap(), 2),
            EventCount("advanced_filters_open", mapOf("from" to "home"), 4),
            EventCount("advanced_filters_open", mapOf("from" to "card"), 5),
            EventCount("printings_open", emptyMap(), 12),
            EventCount("printing_select", mapOf("position" to "2-5", "sort" to "newest"), 6),
            EventCount("printing_select", mapOf("position" to "1", "sort" to "cheapest", "pt_only" to "true"), 2),
            EventCount("tournament_section_view", mapOf("format" to "pauper"), 30),
            EventCount("tournament_section_view", mapOf("format" to "modern"), 10),
            EventCount("deck_open", mapOf("from" to "card"), 4),
            EventCount("deck_open", mapOf("from" to "direct"), 1),
        ),
        topCards = listOf("Lightning Bolt" to 30L, "Sol Ring" to 12L),
        zeroResults = listOf(ZeroResultCount("name", "contra magica", 7)),
    )

    @Test
    fun `titles the week from Monday to Sunday`() {
        assertThat(report.title()).isEqualTo("Uso do Mana Bem — semana de 12/10 a 18/10/2026")
    }

    @Test
    fun `answers the vision's questions first`() {
        assertThat(report.markdown())
            .contains("| Navegadores | 120 | 100 |")
            .contains("| … que vieram também na semana anterior | 45 (38%) | 0 |")
            .contains("Variação de navegadores: +20%.")
    }

    @Test
    fun `searches, terms without result and cards`() {
        assertThat(report.markdown())
            .contains("| Nome | 400 | 40 (10%) |")
            .contains("| Só filtros | 0 | 0 (—) |")
            .contains("| `contra magica` | nome | 7 |")
            .contains("1. Lightning Bolt — 30")
            .contains("trocados para português: 25; com clique em \"Ver na LigaMagic\": 4; " +
                "com as notas de regras abertas em \"Ver mais\": 3. ")
            .contains("Busca avançada aberta: 6 na página inicial, 5 no detalhe da carta. ")
            .contains("Impressões: escolha aberta 12 vezes (3% dos detalhes), outra impressão escolhida 8 vezes.")
            .contains("Decks de torneio: seção \"Em torneios\" vista 40 vezes, deck aberto dela 4 vezes (10%), por link direto 1.")
    }

    @Test
    fun `behaviour, as shares`() {
        assertThat(report.markdown())
            .contains("**Como as buscas terminam** (100): abriu uma carta 80%; buscou de novo 15%; saiu 5%.")
            .contains("**Posição da carta aberta** (80): 1 75%; 2-5 25%; 6-20 0%; outra página 0%.")
            .contains("sugestão 75% (30); Enter 25% (10); pausa ao digitar 0% (0)")
            .contains("- formato: 10; 10% sem resultado")
            .contains("celular 90% (90)")
            .contains("search 5xx: 2")
    }

    @Test
    fun `an empty week says so instead of dividing by zero`() {
        val empty = WeeklyReport(LocalDate.of(2026, 10, 12), emptyMap(), emptyMap(), emptyList(), emptyList(), emptyList())
        assertThat(empty.markdown())
            .contains("Variação de navegadores: sem uso nas duas semanas.")
            .contains("**Aparelhos:** sem dados")
            .contains("**Erros de API:** nenhum.")
            .doesNotContain("NaN")
    }
}
