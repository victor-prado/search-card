package com.victor.mtgcardsearch.sync.service

import tools.jackson.databind.JsonNode
import java.time.LocalDate

/**
 * One Magic Online event, read from the JSON of its page (proposta 016, tarefa 120): a Challenge brings the
 * format, the date, the number of players and each deck's final rank; a League brings a sample of 5-0 decks
 * and only says its format in the name. Who played (name and login id) is read only to join the rank to the
 * deck and never kept.
 */
data class MtgoEventRecord(
    val sourceId: String,
    val name: String,
    val eventType: String,
    val format: String,
    val playedOn: LocalDate,
    val players: Int?,
    val url: String,
    val decks: List<MtgoDeckRecord>,
) {
    /** The event as the writer stores it, with each card name matched by [oracleIds]; a name without a match is left out. */
    fun matched(oracleIds: (String) -> String?) = DeckEvent(
        sourceId, name, eventType, format, playedOn, players, url,
        decks.map { deck ->
            val lines = deck.cards.mapNotNull { card -> oracleIds(card.name)?.let { DeckLine(it, card.sideboard, card.quantity) } }
            DeckEntry(deck.placement, deck.record, lines, missing = deck.cards.size - lines.size)
        },
    )

    companion object {
        /** `pauper-challenge-32-2026-11-3012859891`: the date, then the event id glued to it. */
        private val PAGE_DATE = Regex("""-(\d{4}-\d{2}-\d{2})\d*$""")

        /** The followed format an event page is for, or null when it is for another one. */
        fun formatOf(pageName: String, formats: Collection<String>): String? = formats.firstOrNull { pageName.startsWith("$it-") }

        /** The day in an event page name, or null when it has none. */
        fun dateOf(pageName: String): LocalDate? = PAGE_DATE.find(pageName)?.groupValues?.get(1)?.let(LocalDate::parse)

        fun eventType(pageName: String): String = when {
            "showcase" in pageName -> "showcase"
            "qualifier" in pageName -> "qualifier"
            "challenge" in pageName -> "challenge"
            "league" in pageName -> "league"
            else -> "other"
        }

        /** Reads the event of [pageName] in [format], whose page is [url]. */
        fun from(pageName: String, format: String, url: String, data: JsonNode): MtgoEventRecord {
            val ranks = data.items("final_rank").associate { it.text("loginid") to it.text("rank")?.toIntOrNull() }
            val records = data.items("winloss").associate { it.text("loginid") to record(it) }
            val decks = data.items("decklists").map { deck ->
                MtgoDeckRecord(
                    placement = ranks[deck.text("loginid")],
                    record = deck.field("wins")?.let(::record) ?: records[deck.text("loginid")],
                    cards = cards(deck.items("main_deck"), sideboard = false) + cards(deck.items("sideboard_deck"), sideboard = true),
                )
            }.sortedBy { it.placement ?: Int.MAX_VALUE }
            val day = data.text("starttime")?.take(10) ?: data.text("publish_date")
            return MtgoEventRecord(
                sourceId = data.text("event_id") ?: data.text("instance_id") ?: pageName,
                name = data.text("description") ?: data.text("name") ?: pageName,
                eventType = eventType(pageName),
                format = format,
                playedOn = day?.let(LocalDate::parse) ?: dateOf(pageName) ?: error("No date for event $pageName"),
                players = data.field("player_count")?.text("players")?.toIntOrNull(),
                url = url,
                decks = decks,
            )
        }

        /** `5-0` from a node with `wins` and `losses`, or null without them. */
        private fun record(node: JsonNode): String? = node.text("wins")?.let { w -> node.text("losses")?.let { l -> "$w-$l" } }

        /** The same card can come in several lines (one per MTGO printing): their copies add up. */
        private fun cards(lines: List<JsonNode>, sideboard: Boolean): List<MtgoDeckCard> =
            lines.groupBy { it.field("card_attributes")?.text("card_name").orEmpty() }
                .filterKeys { it.isNotBlank() }
                .map { (name, same) -> MtgoDeckCard(name, sideboard, same.sumOf { it.text("qty")?.toIntOrNull() ?: 0 }) }
                .filter { it.quantity > 0 }

        private fun JsonNode.field(name: String): JsonNode? = get(name)?.takeUnless { it.isNull }

        private fun JsonNode.text(name: String): String? = field(name)?.asString()

        private fun JsonNode.items(name: String): List<JsonNode> = field(name)?.toList().orEmpty()
    }
}

data class MtgoDeckRecord(
    /** The final rank in a Challenge; null in a League. */
    val placement: Int?,
    /** Wins and losses when the event says them, e.g. `5-0` in a League. */
    val record: String?,
    val cards: List<MtgoDeckCard>,
)

/** A card of a deck as the MTGO writes it: matched to the catalog by name in [MtgoCardNames]. */
data class MtgoDeckCard(val name: String, val sideboard: Boolean, val quantity: Int)
