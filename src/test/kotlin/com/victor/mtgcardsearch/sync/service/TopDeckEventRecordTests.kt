package com.victor.mtgcardsearch.sync.service

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.LocalDate

/** Reading TopDeck.gg events: the two real cEDH events of src/test/resources/topdeck/, without players' names. */
class TopDeckEventRecordTests {

    private val events = fixture().map { TopDeckEventRecord.from(it)!! }

    @Test
    fun `an event keeps its id, name, day and players, and only the decks with a list`() {
        assertThat(events.map { listOf(it.tid, it.name, it.playedOn, it.players, it.decks.size) }).containsExactly(
            listOf("sunday-cedh-695", "Sunday CEDH", LocalDate.of(2026, 12, 6), 16, 5),
            listOf("brainstorm-tacomas-cedh-open-10k", "Brainstorm: Tacoma's cEDH Open 10k$", LocalDate.of(2026, 11, 21), 108, 105),
        )
    }

    @Test
    fun `a deck has its place in the standings, its record and its cards, commanders marked`() {
        val deck = events[0].decks[0]

        assertThat(deck.placement).isEqualTo(4)
        assertThat(deck.record).isEqualTo("1-1-2")
        assertThat(deck.cards).hasSize(100)
        assertThat(deck.cards.filter { it.commander }).hasSize(2)
        assertThat(deck.cards).allSatisfy { assertThat(it.oracleId).matches("[0-9a-f-]{36}") }
    }

    @Test
    fun `stickers and attractions are not part of the deck`() {
        val extras = fixture().flatMap { e -> e["standings"].toList() }
            .flatMap { p -> listOf("Stickers", "Attractions").flatMap { part -> p["deckObj"]?.get(part)?.toList().orEmpty() } }
            .map { it["id"].asString() }
        assertThat(extras).isNotEmpty()
        assertThat(events.flatMap { e -> e.decks.flatMap { d -> d.cards.map { it.oracleId } } }).doesNotContainAnyElementsOf(extras)
    }

    @Test
    fun `leagues, team events and events with no list are left out`() {
        val deck = """{"wins": 1, "losses": 0, "draws": 0, "deckObj": {"Commanders": {"Kinnan": {"id": "k", "count": 1}}, "Mainboard": {}}}"""
        assertThat(TopDeckEventRecord.from(json("""{"TID": "a", "startDate": 1796000000, "isLeague": true, "standings": [$deck]}"""))).isNull()
        assertThat(TopDeckEventRecord.from(json("""{"TID": "b", "startDate": 1796000000, "isTeamEvent": true, "standings": [$deck]}"""))).isNull()
        assertThat(TopDeckEventRecord.from(json("""{"TID": "c", "startDate": 1796000000, "standings": [{"deckObj": null}]}"""))).isNull()
        assertThat(TopDeckEventRecord.from(json("""{"TID": "d", "startDate": 1796000000, "standings": [$deck]}"""))?.decks).hasSize(1)
    }

    @Test
    fun `only the cards the catalog has are stored, the deck counts the rest as missing`() {
        val event = events[0]
        val left = event.decks[0].cards.first { !it.commander }.oracleId
        val catalog = event.decks.flatMap { d -> d.cards.map { it.oracleId } }.toSet() - left

        val stored = event.toDeckEvent(catalog)

        assertThat(stored.format).isEqualTo("commander")
        assertThat(stored.eventType).isEqualTo("tournament")
        assertThat(stored.url).isEqualTo("https://topdeck.gg/event/sunday-cedh-695")
        assertThat(stored.decks[0].missing).isEqualTo(1)
        assertThat(stored.decks[0].lines).hasSize(99).noneMatch { it.oracleId == left || it.sideboard }
        assertThat(stored.decks[0].lines.count { it.commander }).isEqualTo(2)
    }

    companion object {
        private val mapper = JsonMapper.builder().build()

        fun json(text: String): JsonNode = mapper.readTree(text)

        fun fixture(): List<JsonNode> =
            mapper.readTree(TopDeckEventRecordTests::class.java.getResource("/topdeck/edh-tournaments.json")!!.readText()).toList()
    }
}
