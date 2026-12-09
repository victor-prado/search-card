package com.victor.mtgcardsearch.deck

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional

/**
 * The V15 tables of the tournament decks (proposta 016, tarefa 122), and the commander mark of V16 (proposta 017), before the sync that fills them (tarefa 123):
 * a deck is tied to its event and to the catalog cards, and follows a card when its representative printing changes.
 * Each test rolls back.
 */
@SpringBootTest
@Transactional
class TournamentDecksSchemaTests(@Autowired private val jdbc: JdbcTemplate) {
    private var tournament = 0L
    private var deck = 0L

    @BeforeEach
    fun insertDeck() {
        card("oracle-delver", "Delver of Secrets // Insectile Aberration")
        card("oracle-counterspell", "Counterspell")
        tournament = jdbc.queryForObject(
            """
            INSERT INTO tournaments (source, source_id, name, event_type, format, played_on, players, url)
            VALUES ('mtgo', '12859891', 'Pauper Challenge 32', 'challenge', 'pauper', DATE '2026-11-30', 50,
                    'https://www.mtgo.com/decklist/pauper-challenge-32-2026-11-3012859891')
            RETURNING id
            """.trimIndent(),
            Long::class.java,
        )!!
        deck = jdbc.queryForObject(
            "INSERT INTO decks (tournament_id, placement) VALUES (?, 3) RETURNING id",
            Long::class.java,
            tournament,
        )!!
        jdbc.update(
            "INSERT INTO deck_cards (deck_id, oracle_id, sideboard, quantity) VALUES (?, 'oracle-delver', false, 4), (?, 'oracle-counterspell', false, 4), (?, 'oracle-counterspell', true, 1)",
            deck, deck, deck,
        )
    }

    @Test
    fun `keeps the main deck and the sideboard of a deck apart`() {
        assertThat(
            jdbc.queryForList(
                "SELECT oracle_id, sideboard, quantity FROM deck_cards WHERE deck_id = ? ORDER BY sideboard, oracle_id",
                deck,
            ).map { listOf(it["oracle_id"], it["sideboard"], (it["quantity"] as Number).toInt()) },
        ).containsExactly(
            listOf("oracle-counterspell", false, 4),
            listOf("oracle-delver", false, 4),
            listOf("oracle-counterspell", true, 1),
        )
        assertThat(jdbc.queryForObject("SELECT incomplete FROM decks WHERE id = ?", Boolean::class.java, deck)).isFalse()
    }

    @Test
    fun `a card is not a commander unless marked, as in the Commander decks of V16`() {
        assertThat(jdbc.queryForList("SELECT DISTINCT commander FROM deck_cards WHERE deck_id = ?", Boolean::class.java, deck)).containsExactly(false)

        jdbc.update("UPDATE deck_cards SET commander = true WHERE deck_id = ? AND oracle_id = 'oracle-delver'", deck)

        assertThat(jdbc.queryForList("SELECT oracle_id FROM deck_cards WHERE deck_id = ? AND commander", String::class.java, deck)).containsExactly("oracle-delver")
    }

    @Test
    fun `follows the card when its representative printing changes`() {
        jdbc.update("UPDATE cached_cards SET oracle_id = 'renamed' WHERE oracle_id = 'oracle-counterspell'")

        assertThat(jdbc.queryForObject("SELECT count(*) FROM deck_cards WHERE oracle_id = 'renamed'", Int::class.java)).isEqualTo(2)
    }

    @Test
    fun `deleting an old event takes its decks and their cards with it`() {
        jdbc.update("DELETE FROM tournaments WHERE id = ?", tournament)

        assertThat(jdbc.queryForObject("SELECT count(*) FROM decks", Int::class.java)).isZero()
        assertThat(jdbc.queryForObject("SELECT count(*) FROM deck_cards", Int::class.java)).isZero()
    }

    @Test
    fun `an event is stored once per source`() {
        assertThatThrownBy {
            jdbc.update(
                """
                INSERT INTO tournaments (source, source_id, name, event_type, format, played_on, url)
                VALUES ('mtgo', '12859891', 'Pauper Challenge 32', 'challenge', 'pauper', DATE '2026-11-30', 'https://www.mtgo.com/')
                """.trimIndent(),
            )
        }.isInstanceOf(DataIntegrityViolationException::class.java)
    }

    @Test
    fun `a card outside the catalog cannot enter a deck`() {
        assertThatThrownBy {
            jdbc.update("INSERT INTO deck_cards (deck_id, oracle_id, sideboard, quantity) VALUES (?, 'not-in-catalog', false, 1)", deck)
        }.isInstanceOf(DataIntegrityViolationException::class.java)
    }

    @Test
    fun `a card is in a deck at least once`() {
        assertThatThrownBy {
            jdbc.update("INSERT INTO deck_cards (deck_id, oracle_id, sideboard, quantity) VALUES (?, 'oracle-delver', true, 0)", deck)
        }.isInstanceOf(DataIntegrityViolationException::class.java)
    }

    @Test
    fun `stores nothing about who played`() {
        val columns = jdbc.queryForList(
            "SELECT column_name FROM information_schema.columns WHERE table_name IN ('tournaments', 'decks', 'deck_cards')",
            String::class.java,
        ).filterNotNull()

        // "players" is only how many played an event
        assertThat(columns).noneMatch { (it.contains("player") && it != "players") || it.contains("login") || it.contains("pilot") }
    }

    private fun card(oracleId: String, name: String) = jdbc.update(
        "INSERT INTO cached_cards (id, oracle_id, name, color_identity, legalities) VALUES (?, ?, ?, '[]'::jsonb, '{}'::jsonb)",
        "id-$oracleId",
        oracleId,
        name,
    )
}
