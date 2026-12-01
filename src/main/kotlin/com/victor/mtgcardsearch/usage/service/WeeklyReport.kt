package com.victor.mtgcardsearch.usage.service

import com.victor.mtgcardsearch.usage.repository.EventCount
import com.victor.mtgcardsearch.usage.repository.ZeroResultCount
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import kotlin.math.roundToInt

/**
 * The numbers of one week (proposals 003 and 008), and their Markdown for the weekly GitHub issue.
 * Pure: [UsageReportJob] reads the data, this only formats it.
 */
data class WeeklyReport(
    /** Monday of the week. */
    val week: LocalDate,
    val daily: Map<String, Long>,
    val previousDaily: Map<String, Long>,
    val events: List<EventCount>,
    val topCards: List<Pair<String, Long>>,
    val zeroResults: List<ZeroResultCount>,
) {
    fun title(): String = "Uso do Mana Bem — semana de ${week.format(DAY)} a ${week.plusDays(6).format(DAY_YEAR)}"

    fun markdown(): String = buildString {
        val browsers = daily.n("visit.week_first")
        val returning = daily.n("visit.week_returning")
        val previous = previousDaily.n("visit.week_first")

        appendLine("## Gente usando")
        appendLine()
        appendLine("| | Esta semana | Semana anterior |")
        appendLine("|---|---:|---:|")
        appendLine("| Navegadores | $browsers | $previous |")
        appendLine("| … que vieram também na semana anterior | $returning (${pct(returning, browsers)}) | ${previousDaily.n("visit.week_returning")} |")
        appendLine("| … pela primeira vez | ${daily.n("visit.first_ever")} | ${previousDaily.n("visit.first_ever")} |")
        appendLine("| Visitas (um navegador num dia) | ${daily.n("visit.daily")} | ${previousDaily.n("visit.daily")} |")
        appendLine()
        appendLine("Variação de navegadores: ${change(browsers, previous)}.")
        appendLine()

        appendLine("## Buscas")
        appendLine()
        appendLine("| Modo | Buscas | Sem resultado |")
        appendLine("|---|---:|---:|")
        for ((mode, label) in listOf("name" to "Nome", "text" to "Texto da carta", "browse" to "Só filtros")) {
            val total = daily.n("search.$mode")
            val empty = daily.n("search.$mode.empty")
            appendLine("| $label | $total | $empty (${pct(empty, total)}) |")
        }
        appendLine()
        val suggestions = daily.n("autocomplete")
        appendLine("Sugestões pedidas: $suggestions, ${daily.n("autocomplete.empty")} sem nenhuma; " +
            "${daily.n("autocomplete.matched_pt")} com a primeira pelo nome em português. " +
            "Detalhes abertos: ${daily.n("detail.views")}; trocados para português: ${count("detail_lang_pt")}; " +
            "com clique em \"Ver na LigaMagic\": ${count("price_link")}; " +
            "com as notas de regras abertas em \"Ver mais\": ${count("rulings_more")}. " +
            "Busca avançada aberta: ${advancedFromHome()} na página inicial, " +
            "${events.filter { it.name == "advanced_filters_open" }.sum("from", "card")} no detalhe da carta. " +
            "Impressões: escolha aberta ${count("printings_open")} vezes " +
            "(${pct(count("printings_open"), daily.n("detail.views"))} dos detalhes), outra impressão escolhida " +
            "${count("printing_select")} vezes. " +
            "Decks de torneio: seção \"Em torneios\" vista ${count("tournament_section_view")} vezes, " +
            "deck aberto dela ${deckOpens("card")} vezes (${pct(deckOpens("card"), count("tournament_section_view"))}), " +
            "por link direto ${deckOpens("direct")}.")
        appendLine()

        appendLine("### Termos sem resultado")
        appendLine()
        if (zeroResults.isEmpty()) appendLine("Nenhum.") else {
            appendLine("| Termo | Modo | Vezes |")
            appendLine("|---|---|---:|")
            zeroResults.forEach { appendLine("| `${it.term.replace("`", "'")}` | ${MODE[it.mode] ?: it.mode} | ${it.count} |") }
        }
        appendLine()

        appendLine("### Cartas mais abertas")
        appendLine()
        if (topCards.isEmpty()) appendLine("Nenhuma.") else topCards.forEachIndexed { i, (name, n) -> appendLine("${i + 1}. $name — $n") }
        appendLine()

        appendLine("## Comportamento")
        appendLine()
        val outcomes = events.filter { it.name == "search_outcome" }
        val ended = outcomes.sumOf { it.count }
        appendLine("**Como as buscas terminam** ($ended): " + listOf(
            "clicked" to "abriu uma carta", "refined" to "buscou de novo", "abandoned" to "saiu",
        ).joinToString("; ") { (key, label) -> "$label ${pct(outcomes.sum("outcome", key), ended)}" } + ".")
        val clicks = outcomes.filter { it.props["outcome"] == "clicked" }
        val clicked = clicks.sumOf { it.count }
        appendLine()
        appendLine("**Posição da carta aberta** ($clicked): " + listOf("1", "2-5", "6-20", "next_page").joinToString("; ") {
            "${if (it == "next_page") "outra página" else it} ${pct(clicks.sum("position", it), clicked)}"
        } + ".")
        appendLine()
        appendLine("**Como as buscas começam:** " + distribution("search_entry", "via",
            mapOf("suggestion" to "sugestão", "enter" to "Enter", "debounce" to "pausa ao digitar")) + ".")
        appendLine()
        appendLine("**Posição da sugestão escolhida:** " + distribution("search_entry", "suggestion_position",
            mapOf("1" to "1ª", "2-3" to "2ª–3ª", "4-10" to "4ª ou depois")) + ".")
        appendLine()
        appendLine("**Filtros usados** (buscas com o filtro; quantas sem resultado):")
        appendLine()
        val filters = events.filter { it.name == "filter_used" }.groupBy { it.props["filter"] }
        if (filters.isEmpty()) appendLine("Nenhum.") else filters.entries.sortedByDescending { e -> e.value.sumOf { it.count } }
            .forEach { (filter, rows) ->
                val total = rows.sumOf { it.count }
                appendLine("- ${FILTER[filter] ?: filter}: $total; ${pct(rows.sum("result", "none"), total)} sem resultado")
            }
        appendLine()
        appendLine("**Aparelhos:** " + distribution("client", "device",
            mapOf("phone" to "celular", "tablet" to "tablet", "desktop" to "computador")) +
            "; PWA instalado: " + distribution("client", "display", mapOf("standalone" to "sim", "browser" to "não")) + ".")
        appendLine()
        appendLine("**Tempo das buscas:** " + distribution("search_time", "duration",
            mapOf("<0.5s" to "menos de 0,5 s", "0.5-2s" to "0,5–2 s", ">2s" to "mais de 2 s")) + ".")
        appendLine()
        val errors = events.filter { it.name == "api_error" }
        appendLine("**Erros de API:** " + if (errors.isEmpty()) "nenhum." else errors.sortedByDescending { it.count }
            .joinToString("; ") { "${it.props["endpoint"]} ${it.props["kind"]}: ${it.count}" } + ".")
        appendLine()
        appendLine("---")
        appendLine("_Só totais, sem identificar ninguém (propostas 003 e 008). Consultas em `docs/uso.md`._")
    }

    private fun count(name: String): Long = events.filter { it.name == name }.sumOf { it.count }

    /** The advanced filters opened on the home page; before proposal 012 it was the only place, so no `from` counts too. */
    private fun advancedFromHome(): Long =
        events.filter { it.name == "advanced_filters_open" && it.props["from"] != "card" }.sumOf { it.count }

    /** Tournament deck pages opened [from] the card detail's section or straight (proposta 016: the bar is 5% of the views). */
    private fun deckOpens(from: String): Long = events.filter { it.name == "deck_open" }.sum("from", from)

    private fun List<EventCount>.sum(prop: String, value: String): Long =
        filter { it.props[prop] == value }.sumOf { it.count }

    /** "label 40% (12)" for each value of [prop] in [name] events, of those that have it. */
    private fun distribution(name: String, prop: String, labels: Map<String, String>): String {
        val rows = events.filter { it.name == name && prop in it.props }
        val total = rows.sumOf { it.count }
        if (total == 0L) return "sem dados"
        return labels.entries.joinToString("; ") { (key, label) ->
            val n = rows.sum(prop, key)
            "$label ${pct(n, total)} ($n)"
        }
    }

    private fun Map<String, Long>.n(metric: String): Long = this[metric] ?: 0

    private companion object {
        val DAY: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM")
        val DAY_YEAR: DateTimeFormatter = DateTimeFormatter.ofPattern("dd/MM/yyyy")
        val MODE = mapOf("name" to "nome", "text" to "texto")
        val FILTER = mapOf(
            "color" to "cores", "color_scope" to "relação com as cores", "type" to "tipo", "cmc" to "valor de mana",
            "rarity" to "raridade", "format" to "formato", "sort" to "ordenação",
        )

        fun pct(part: Long, total: Long): String =
            if (total == 0L) "—" else "${(part * 100.0 / total).roundToInt()}%"

        fun change(now: Long, before: Long): String = when {
            before == 0L && now == 0L -> "sem uso nas duas semanas"
            before == 0L -> "primeira semana com uso"
            else -> {
                val delta = ((now - before) * 100.0 / before).roundToInt()
                if (delta >= 0) "+$delta%" else "$delta%"
            }
        }
    }
}
