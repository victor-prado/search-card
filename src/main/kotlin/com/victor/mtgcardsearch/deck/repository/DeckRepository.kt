package com.victor.mtgcardsearch.deck.repository

import com.victor.mtgcardsearch.deck.domain.DeckCard
import com.victor.mtgcardsearch.deck.domain.DeckSummary
import com.victor.mtgcardsearch.deck.domain.FormatShare
import com.victor.mtgcardsearch.deck.domain.Tournament
import com.victor.mtgcardsearch.price.repository.ExchangeRateRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.sql.Date
import java.time.LocalDate

/** Reads tournaments, decks and deck_cards (V15), which the MTGO decklist sync writes (proposta 016). */
@Repository
class DeckRepository(private val jdbc: JdbcTemplate) {

    /** For each format with a deck with the card [oracleId] played from [since] on, how often it shows up. */
    fun formatShares(oracleId: String, since: LocalDate): List<FormatShare> =
        jdbc.query(
            """
            WITH period AS (
                SELECT d.id, t.format FROM decks d JOIN tournaments t ON t.id = d.tournament_id WHERE t.played_on >= ?
            ), totals AS (
                SELECT format, count(*) AS decks FROM period GROUP BY format
            ), with_card AS (
                SELECT p.format, p.id,
                       sum(c.quantity) FILTER (WHERE NOT c.sideboard) AS main,
                       sum(c.quantity) AS copies
                FROM period p JOIN deck_cards c ON c.deck_id = p.id
                WHERE c.oracle_id = ?
                GROUP BY p.format, p.id
            )
            SELECT w.format, t.decks, count(*) AS decks_with_card,
                   round(count(*)::numeric / t.decks, 3) AS share,
                   round(avg(w.copies), 1) AS avg_copies,
                   round(coalesce(sum(w.main), 0)::numeric / sum(w.copies), 2) AS mainboard_share
            FROM with_card w JOIN totals t ON t.format = w.format
            GROUP BY w.format, t.decks
            ORDER BY share DESC, w.format
            """.trimIndent(),
            { rs, _ ->
                FormatShare(
                    format = rs.getString("format"),
                    deckCount = rs.getInt("decks"),
                    decksWithCard = rs.getInt("decks_with_card"),
                    share = rs.getBigDecimal("share"),
                    avgCopies = rs.getBigDecimal("avg_copies"),
                    mainboardShare = rs.getBigDecimal("mainboard_share"),
                )
            },
            Date.valueOf(since), oracleId,
        )

    /** The newest decks with the card [oracleId] played from [since] on: newest event first, best rank first. */
    fun recentWithCard(oracleId: String, since: LocalDate, limit: Int): List<DeckSummary> =
        jdbc.query(
            """
            SELECT d.id, t.name, t.event_type, t.format, t.played_on, t.players, d.placement, d.record, sum(c.quantity) AS copies
            FROM deck_cards c
            JOIN decks d ON d.id = c.deck_id
            JOIN tournaments t ON t.id = d.tournament_id
            WHERE c.oracle_id = ? AND t.played_on >= ?
            GROUP BY d.id, t.id
            ORDER BY t.played_on DESC, t.id DESC, d.placement NULLS LAST, d.id
            LIMIT ?
            """.trimIndent(),
            { rs, _ ->
                DeckSummary(
                    id = rs.getLong("id"),
                    event = rs.getString("name"),
                    eventType = rs.getString("event_type"),
                    format = rs.getString("format"),
                    playedOn = rs.getObject("played_on", LocalDate::class.java),
                    players = rs.getObject("players") as Int?,
                    placement = rs.getObject("placement") as Int?,
                    record = rs.getString("record"),
                    copies = rs.getInt("copies"),
                )
            },
            oracleId, Date.valueOf(since), limit,
        )

    /** The deck [id] and its event, without the cards; null when it does not exist (or was deleted by the retention). */
    fun findDeck(id: Long): DeckRow? =
        jdbc.query(
            """
            SELECT d.id, d.placement, d.record, d.incomplete, t.name, t.event_type, t.format, t.played_on, t.players, t.source, t.url
            FROM decks d JOIN tournaments t ON t.id = d.tournament_id
            WHERE d.id = ?
            """.trimIndent(),
            { rs, _ ->
                DeckRow(
                    id = rs.getLong("id"),
                    placement = rs.getObject("placement") as Int?,
                    record = rs.getString("record"),
                    incomplete = rs.getBoolean("incomplete"),
                    event = Tournament(
                        name = rs.getString("name"),
                        eventType = rs.getString("event_type"),
                        format = rs.getString("format"),
                        playedOn = rs.getObject("played_on", LocalDate::class.java),
                        players = rs.getObject("players") as Int?,
                        source = rs.getString("source"),
                        url = rs.getString("url"),
                    ),
                )
            },
            id,
        ).firstOrNull()

    /** The cards of the deck [deckId]: main deck first, then by mana value and name. */
    fun cards(deckId: Long): List<DeckCard> =
        jdbc.query(
            """
            SELECT c.id, c.name, c.type_line, c.mana_cost, c.cmc, c.image_url, c.price_usd, ${ExchangeRateRepository.PRICE_BRL_SQL},
                   t.printed_name, dc.quantity, dc.sideboard
            FROM deck_cards dc
            JOIN cached_cards c ON c.oracle_id = dc.oracle_id
            LEFT JOIN card_translations t ON t.oracle_id = c.oracle_id AND t.lang = 'pt'
            WHERE dc.deck_id = ?
            ORDER BY dc.sideboard, c.cmc, c.name
            """.trimIndent(),
            { rs, _ ->
                DeckCard(
                    id = rs.getString("id"),
                    name = rs.getString("name"),
                    printedName = rs.getString("printed_name"),
                    typeLine = rs.getString("type_line"),
                    manaCost = rs.getString("mana_cost"),
                    cmc = rs.getBigDecimal("cmc"),
                    imageUrl = rs.getString("image_url"),
                    quantity = rs.getInt("quantity"),
                    sideboard = rs.getBoolean("sideboard"),
                    priceUsd = rs.getBigDecimal("price_usd"),
                    priceBrl = rs.getBigDecimal("price_brl"),
                )
            },
            deckId,
        )

    data class DeckRow(val id: Long, val placement: Int?, val record: String?, val incomplete: Boolean, val event: Tournament)
}
