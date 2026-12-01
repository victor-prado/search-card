package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.MtgoClient
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import tools.jackson.databind.json.JsonMapper
import java.time.LocalDate

/** Reads the real event pages in src/test/resources/mtgo/ (trimmed, with made-up players; tarefa 120). */
class MtgoEventRecordTests {
    private val mapper = JsonMapper.builder().build()

    private fun read(file: String, page: String, format: String) = MtgoEventRecord.from(
        page,
        format,
        "https://www.mtgo.com/decklist/$page",
        MtgoClient.eventData(javaClass.getResource("/mtgo/$file")!!.readText(), mapper)!!,
    )

    @Test
    fun `a Challenge brings its date, players and each deck's rank and record`() {
        val event = read("pauper-challenge-32.html", "pauper-challenge-32-2026-11-3012859891", "pauper")

        assertThat(event.sourceId).isEqualTo("12859891")
        assertThat(event.name).isEqualTo("Pauper Challenge 32")
        assertThat(event.eventType).isEqualTo("challenge")
        assertThat(event.format).isEqualTo("pauper")
        assertThat(event.playedOn).isEqualTo(LocalDate.of(2026, 11, 30))
        assertThat(event.players).isEqualTo(50)
        assertThat(event.url).isEqualTo("https://www.mtgo.com/decklist/pauper-challenge-32-2026-11-3012859891")
        // Best rank first
        assertThat(event.decks.map { it.placement to it.record }).containsExactly(7 to "4-3", 10 to "4-2", 16 to "4-2", 25 to "3-3")
    }

    @Test
    fun `a deck has 60 cards and 15 in the sideboard, with the lines of one card added up`() {
        val event = read("pauper-challenge-32.html", "pauper-challenge-32-2026-11-3012859891", "pauper")

        event.decks.forEach { deck ->
            assertThat(deck.cards.filterNot { it.sideboard }.sumOf { it.quantity }).isEqualTo(60)
            assertThat(deck.cards.filter { it.sideboard }.sumOf { it.quantity }).isEqualTo(15)
            assertThat(deck.cards.map { it.name to it.sideboard }).doesNotHaveDuplicates()
        }
    }

    @Test
    fun `a League brings 5-0 decks without rank, players or format`() {
        val event = read("pauper-league.html", "pauper-league-2026-11-2511345", "pauper")

        assertThat(event.sourceId).isEqualTo("11345_2026-11-25")
        assertThat(event.name).isEqualTo("Pauper League")
        assertThat(event.eventType).isEqualTo("league")
        assertThat(event.playedOn).isEqualTo(LocalDate.of(2026, 11, 25))
        assertThat(event.players).isNull()
        assertThat(event.decks.map { it.placement to it.record }).containsOnly(null to "5-0").hasSize(3)
    }

    @Test
    fun `keeps the names as the MTGO writes them`() {
        val names = read("modern-challenge-32.html", "modern-challenge-32-2026-11-2912859880", "modern").decks.flatMap { d -> d.cards.map { it.name } }

        assertThat(names).contains("Wear/Tear", "Ajani, Nacatl Pariah")
    }

    @Test
    fun `tells the format, the day and the kind of event from the page name`() {
        val formats = listOf("pauper", "modern")

        assertThat(MtgoEventRecord.formatOf("modern-league-2026-11-2811337", formats)).isEqualTo("modern")
        assertThat(MtgoEventRecord.formatOf("legacy-challenge-32-2026-11-3012859889", formats)).isNull()
        assertThat(MtgoEventRecord.formatOf("premodern-league-2026-12-0111377", formats)).isNull()
        assertThat(MtgoEventRecord.dateOf("pauper-challenge-32-2026-11-3012859891")).isEqualTo(LocalDate.of(2026, 11, 30))
        assertThat(MtgoEventRecord.dateOf("vintage-cube-cardlist")).isNull()
        assertThat(MtgoEventRecord.eventType("modern-showcase-challenge-2026-11-2912859000")).isEqualTo("showcase")
        assertThat(MtgoEventRecord.eventType("modern-rc-qualifier-2026-11-2212859000")).isEqualTo("qualifier")
        assertThat(MtgoEventRecord.eventType("modern-last-chance-2026-12-0112859915")).isEqualTo("other")
    }

    @Test
    fun `finds each event page in the monthly index once`() {
        val links = MtgoClient.eventLinks(javaClass.getResource("/mtgo/decklists-2026-11.html")!!.readText())

        assertThat(links).hasSize(6).doesNotHaveDuplicates().contains("pauper-league-2026-11-2511345")
    }

    @Test
    fun `a page without decklist data has none`() {
        assertThat(MtgoClient.eventData("<html><script>window.MTGO = {};</script></html>", mapper)).isNull()
    }
}
