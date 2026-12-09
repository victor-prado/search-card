package com.victor.mtgcardsearch.sync.service

import tools.jackson.databind.JsonNode
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset

/**
 * A completed cEDH event of TopDeck.gg (proposta 017), as read from `POST /v2/tournaments`: only what the Mana Bem
 * shows. The players' names and ids, where a list was imported from and the venue are left out on reading
 * (princípio 4).
 */
data class TopDeckEventRecord(
    val tid: String,
    val name: String,
    val playedOn: LocalDate,
    /** Everyone in the standings, with a public list or not. */
    val players: Int,
    /** Only the players with a structured list; most events publish them for most players. */
    val decks: List<TopDeckDeckRecord>,
) {
    /** The event as the writer stores it: each card by the oracle_id the list carries, if the catalog has it. */
    fun toDeckEvent(catalog: Set<String>) = DeckEvent(
        sourceId = tid,
        name = name,
        eventType = EVENT_TYPE,
        format = FORMAT,
        playedOn = playedOn,
        players = players,
        url = "$EVENT_URL/$tid",
        decks = decks.map { deck ->
            val lines = deck.cards.filter { it.oracleId in catalog }.map { DeckLine(it.oracleId, false, it.quantity, it.commander) }
            DeckEntry(deck.placement, deck.record, lines, missing = deck.cards.size - lines.size)
        },
    )

    companion object {
        const val FORMAT = "commander"
        const val EVENT_TYPE = "tournament"
        const val EVENT_URL = "https://topdeck.gg/event"

        /** The parts of a list that are the deck: Stickers and Attractions are left out. */
        private val PARTS = mapOf("Commanders" to true, "Mainboard" to false)

        /** The event in [node], or null when it is no use: a league, a team event, or no structured list at all. */
        fun from(node: JsonNode): TopDeckEventRecord? {
            val tid = node.text("TID") ?: return null
            if (node.flag("isLeague") || node.flag("isTeamEvent")) return null
            val start = node.field("startDate")?.asLong() ?: return null
            val standings = node.field("standings")?.toList().orEmpty()
            // The standings come in final order: the index is the placement
            val decks = standings.mapIndexedNotNull { index, player ->
                val list = player.field("deckObj") ?: return@mapIndexedNotNull null
                val cards = PARTS.flatMap { (part, commander) ->
                    list.field(part)?.properties()?.mapNotNull { (_, card) ->
                        val oracleId = card.text("id") ?: return@mapNotNull null
                        TopDeckDeckCard(oracleId, card.field("count")?.asInt()?.takeIf { it > 0 } ?: 1, commander)
                    }.orEmpty()
                }
                TopDeckDeckRecord(index + 1, record(player), cards).takeIf { cards.isNotEmpty() }
            }
            if (decks.isEmpty()) return null
            return TopDeckEventRecord(
                tid = tid,
                name = node.text("tournamentName") ?: tid,
                playedOn = LocalDate.ofInstant(Instant.ofEpochSecond(start), ZoneOffset.UTC),
                players = standings.size,
                decks = decks,
            )
        }

        /** Wins, losses and draws, as TopDeck.gg shows them: `4-1-2`. */
        private fun record(player: JsonNode): String? {
            val wins = player.field("wins")?.asInt() ?: return null
            val losses = player.field("losses")?.asInt() ?: return null
            val draws = player.field("draws")?.asInt() ?: 0
            return "$wins-$losses-$draws"
        }

        private fun JsonNode.field(name: String): JsonNode? = get(name)?.takeUnless { it.isNull }

        private fun JsonNode.text(name: String): String? = field(name)?.asString()?.takeIf { it.isNotBlank() }

        private fun JsonNode.flag(name: String): Boolean = field(name)?.asBoolean() ?: false
    }
}

data class TopDeckDeckRecord(val placement: Int, val record: String?, val cards: List<TopDeckDeckCard>)

data class TopDeckDeckCard(val oracleId: String, val quantity: Int, val commander: Boolean)
