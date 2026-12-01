package com.victor.mtgcardsearch.sync.service

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Date
import java.time.LocalDate

/** Reads and writes for [MtgoDecklistSyncService], in plain JDBC like the other sync writers. */
@Repository
class DecklistWriter(private val jdbc: JdbcTemplate) {

    /** Name → oracle_id of every catalog card, for [MtgoCardNames]. */
    fun catalogNames(): Map<String, String> {
        val names = HashMap<String, String>()
        jdbc.query("SELECT name, oracle_id FROM cached_cards") { rs -> names[rs.getString(1)] = rs.getString(2) }
        return names
    }

    /** The page of every event of [source] already stored from [since] on: those are not read again. */
    fun storedUrls(source: String, since: LocalDate): Set<String> =
        jdbc.queryForList("SELECT url FROM tournaments WHERE source = ? AND played_on >= ?", String::class.java, source, Date.valueOf(since))
            .filterNotNull().toHashSet()

    /**
     * Stores [event] with its decks, each with the cards [oracleIds] matched; a card it could not match marks
     * its deck incomplete. An event already stored (same source and id) is left as it is. Returns the decks
     * stored and the card lines left out. Must run inside a transaction.
     */
    fun insert(source: String, event: MtgoEventRecord, oracleIds: (String) -> String?): Inserted {
        // ON CONFLICT DO NOTHING returns no row for an event already stored
        val tournamentId = jdbc.query(
            """
            INSERT INTO tournaments (source, source_id, name, event_type, format, played_on, players, url)
            VALUES (?, ?, ?, ?, ?, ?, ?, ?)
            ON CONFLICT (source, source_id) DO NOTHING
            RETURNING id
            """.trimIndent(),
            { rs, _ -> rs.getLong(1) },
            source, event.sourceId, event.name.take(255), event.eventType, event.format, Date.valueOf(event.playedOn), event.players, event.url,
        ).firstOrNull() ?: return Inserted(0, 0)
        var skipped = 0
        event.decks.forEach { deck ->
            val matched = deck.cards.mapNotNull { card -> oracleIds(card.name)?.let { it to card } }
            // Two MTGO names can be the same catalog card (a front face and its whole name): their copies add up
            val lines = matched.groupBy({ (oracleId, card) -> oracleId to card.sideboard }, { (_, card) -> card.quantity })
                .map { (key, quantities) -> Triple(key.first, key.second, quantities.sum()) }
            val missing = deck.cards.size - matched.size
            skipped += missing
            val deckId = jdbc.queryForObject(
                "INSERT INTO decks (tournament_id, placement, record, incomplete) VALUES (?, ?, ?, ?) RETURNING id",
                Long::class.java,
                tournamentId, deck.placement, deck.record?.take(10), missing > 0,
            )!!
            jdbc.batchUpdate(
                "INSERT INTO deck_cards (deck_id, oracle_id, sideboard, quantity) VALUES (?, ?, ?, ?)",
                lines,
                lines.size.coerceAtLeast(1),
            ) { ps, (oracleId, sideboard, quantity) ->
                ps.setLong(1, deckId)
                ps.setString(2, oracleId)
                ps.setBoolean(3, sideboard)
                ps.setShort(4, quantity.coerceAtMost(Short.MAX_VALUE.toInt()).toShort())
            }
        }
        return Inserted(event.decks.size, skipped)
    }

    /** Deletes the events played before [before], with their decks. Returns how many events went. */
    fun deleteBefore(before: LocalDate): Int = jdbc.update("DELETE FROM tournaments WHERE played_on < ?", Date.valueOf(before))

    data class Inserted(val decks: Int, val skippedCards: Int)
}
