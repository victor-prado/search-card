package com.victor.mtgcardsearch.deck.repository

import com.victor.mtgcardsearch.deck.domain.CardRef
import com.victor.mtgcardsearch.deck.domain.CommanderPick
import com.victor.mtgcardsearch.deck.domain.DeckCard
import com.victor.mtgcardsearch.deck.domain.DeckSummary
import com.victor.mtgcardsearch.deck.domain.FormatShare
import com.victor.mtgcardsearch.deck.domain.Tournament
import com.victor.mtgcardsearch.price.repository.ExchangeRateRepository
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.jdbc.core.RowMapper
import org.springframework.stereotype.Repository
import java.sql.Date
import java.time.LocalDate

/** Reads tournaments, decks and deck_cards (V15, V16), which the MTGO and TopDeck.gg decklist syncs write (propostas 016 e 017). */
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

    /**
     * The newest decks with the card [oracleId] played from [since] on, at most [limit] of each format: newest event
     * first, best rank first.
     */
    fun recentWithCard(oracleId: String, since: LocalDate, limit: Int): List<DeckSummary> =
        jdbc.query(
            """
            SELECT * FROM (
                SELECT d.id, t.name, t.event_type, t.format, t.played_on, t.players, d.placement, d.record, sum(c.quantity) AS copies,
                       row_number() OVER (PARTITION BY t.format ORDER BY t.played_on DESC, t.id DESC, d.placement NULLS LAST, d.id) AS n,
                       t.id AS tournament_id
                FROM deck_cards c
                JOIN decks d ON d.id = c.deck_id
                JOIN tournaments t ON t.id = d.tournament_id
                WHERE c.oracle_id = ? AND t.played_on >= ?
                GROUP BY d.id, t.id
            ) recent
            WHERE n <= ?
            ORDER BY played_on DESC, tournament_id DESC, placement NULLS LAST, id
            """.trimIndent(),
            summary,
            oracleId, Date.valueOf(since), limit,
        )

    /**
     * Commander (proposta 017): the commanders, or pairs, most often leading the decks played from [since] on that
     * have the card [oracleId] among the other 99, at most [limit], most decks first.
     */
    fun topCommanders(oracleId: String, since: LocalDate, limit: Int): List<CommanderPick> =
        jdbc.query(
            """
            WITH with_card AS (
                SELECT DISTINCT c.deck_id
                FROM deck_cards c JOIN decks d ON d.id = c.deck_id JOIN tournaments t ON t.id = d.tournament_id
                WHERE c.oracle_id = ? AND NOT c.commander AND t.format = 'commander' AND t.played_on >= ?
            ), led_by AS (
                SELECT w.deck_id, string_agg(k.id || E'\t' || k.name, E'\n' ORDER BY k.name) AS commanders
                FROM with_card w
                JOIN deck_cards dc ON dc.deck_id = w.deck_id AND dc.commander
                JOIN cached_cards k ON k.oracle_id = dc.oracle_id
                GROUP BY w.deck_id
            )
            SELECT commanders, count(*) AS decks FROM led_by GROUP BY commanders ORDER BY decks DESC, commanders LIMIT ?
            """.trimIndent(),
            { rs, _ -> CommanderPick(cardRefs(rs.getString("commanders")), rs.getInt("decks")) },
            oracleId, Date.valueOf(since), limit,
        )

    /** Commander: how many decks played from [since] on the card [oracleId] leads, as the commander or one of two. */
    fun commandingCount(oracleId: String, since: LocalDate): Int =
        jdbc.queryForObject(
            """
            SELECT count(*) FROM deck_cards c JOIN decks d ON d.id = c.deck_id JOIN tournaments t ON t.id = d.tournament_id
            WHERE c.oracle_id = ? AND c.commander AND t.played_on >= ?
            """.trimIndent(),
            Int::class.java,
            oracleId, Date.valueOf(since),
        )!!

    /** Commander: the deck the card [oracleId] led from [since] on with the best placement, most players first, then the newest. */
    fun bestCommanded(oracleId: String, since: LocalDate): DeckSummary? =
        jdbc.query(
            """
            SELECT d.id, t.name, t.event_type, t.format, t.played_on, t.players, d.placement, d.record, c.quantity AS copies
            FROM deck_cards c JOIN decks d ON d.id = c.deck_id JOIN tournaments t ON t.id = d.tournament_id
            WHERE c.oracle_id = ? AND c.commander AND t.played_on >= ?
            ORDER BY d.placement NULLS LAST, t.players DESC NULLS LAST, t.played_on DESC, d.id
            LIMIT 1
            """.trimIndent(),
            summary,
            oracleId, Date.valueOf(since),
        ).firstOrNull()

    /** The commanders of each of the decks [deckIds], in alphabetical order; decks without one are left out. */
    fun commandersOf(deckIds: Collection<Long>): Map<Long, List<CardRef>> {
        if (deckIds.isEmpty()) return emptyMap()
        val result = LinkedHashMap<Long, MutableList<CardRef>>()
        jdbc.query(
            """
            SELECT dc.deck_id, k.id, k.name FROM deck_cards dc JOIN cached_cards k ON k.oracle_id = dc.oracle_id
            WHERE dc.commander AND dc.deck_id = ANY (?)
            ORDER BY dc.deck_id, k.name
            """.trimIndent(),
            { rs -> result.getOrPut(rs.getLong("deck_id")) { mutableListOf() } += CardRef(rs.getString("id"), rs.getString("name")) },
            deckIds.toTypedArray(),
        )
        return result
    }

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

    /** The cards of the deck [deckId]: the commanders, the main deck, the sideboard, then by mana value and name. */
    fun cards(deckId: Long): List<DeckCard> =
        jdbc.query(
            """
            SELECT c.id, c.name, c.type_line, c.mana_cost, c.cmc, c.image_url, c.price_usd, ${ExchangeRateRepository.PRICE_BRL_SQL},
                   t.printed_name, dc.quantity, dc.sideboard, dc.commander
            FROM deck_cards dc
            JOIN cached_cards c ON c.oracle_id = dc.oracle_id
            LEFT JOIN card_translations t ON t.oracle_id = c.oracle_id AND t.lang = 'pt'
            WHERE dc.deck_id = ?
            ORDER BY dc.commander DESC, dc.sideboard, c.cmc, c.name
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
                    commander = rs.getBoolean("commander"),
                    priceUsd = rs.getBigDecimal("price_usd"),
                    priceBrl = rs.getBigDecimal("price_brl"),
                )
            },
            deckId,
        )

    private val summary = RowMapper { rs, _ ->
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
    }

    /** `id<TAB>name` lines, as the string_agg of [topCommanders] joins them. */
    private fun cardRefs(lines: String): List<CardRef> = lines.split('\n').map { line ->
        val (id, name) = line.split('\t', limit = 2)
        CardRef(id, name)
    }

    data class DeckRow(val id: Long, val placement: Int?, val record: String?, val incomplete: Boolean, val event: Tournament)
}
