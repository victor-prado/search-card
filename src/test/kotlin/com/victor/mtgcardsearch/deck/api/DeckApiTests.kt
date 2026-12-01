package com.victor.mtgcardsearch.deck.api

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Import
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpStatus
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset

/**
 * The tournament decks API end to end (MockMvc → service → test database), rolled back after each test.
 * "Today" is 2026-12-01, so the last 4 weeks start on 2026-11-04.
 *
 * Pauper, in the period: four decks, three with Delver (4, 4 and 2 copies, the last two in the sideboard) and two
 * with Counterspell. Modern: one deck, without Delver. An older Pauper deck with Delver is out of the period.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(DeckApiTests.Config::class)
class DeckApiTests(
    @Autowired private val mvc: MockMvcTester,
    @Autowired private val jdbc: JdbcTemplate,
) {
    private val deckIds = mutableMapOf<String, Long>()

    @BeforeEach
    fun seed() {
        card("delver", "Delver of Secrets // Insectile Aberration", "Creature — Human Wizard // Creature — Human Insect", "{U}", 1, "0.33")
        card("counterspell", "Counterspell", "Instant", "{U}{U}", 2, "2.00")
        card("island", "Island", "Basic Land — Island", null, 0, null)
        jdbc.update("INSERT INTO card_translations (oracle_id, lang, printed_name) VALUES ('oracle-counterspell', 'pt', 'Contramágica')")
        jdbc.update("INSERT INTO exchange_rates (rate_date, usd_brl) VALUES ('2026-11-28', 5.0000), ('2026-11-30', 5.5000)")

        val challenge = event("12859891", "Pauper Challenge 32", "challenge", "pauper", "2026-11-30", 50)
        val league = event("11345_2026-11-25", "Pauper League", "league", "pauper", "2026-11-25", null)
        val modern = event("12859880", "Modern Challenge 32", "challenge", "modern", "2026-11-29", 49)
        val old = event("12000000", "Pauper Challenge 32", "challenge", "pauper", "2026-10-01", 40)

        deck("third", challenge, placement = 3, cards = listOf("delver" to 4, "counterspell" to 4, "island" to 18))
        deck("seventh", challenge, placement = 7, cards = listOf("counterspell" to 2, "island" to 20))
        deck("league", league, record = "5-0", cards = listOf("delver" to 4, "island" to 17), side = listOf("counterspell" to 1))
        deck("sideboard", league, record = "5-0", cards = listOf("island" to 20), side = listOf("delver" to 2))
        deck("modern", modern, placement = 1, cards = listOf("counterspell" to 3))
        deck("old", old, placement = 1, cards = listOf("delver" to 4))
    }

    @Test
    fun `a card's tournaments say how much it is played by format in the last 4 weeks`() {
        assertThat(mvc.get().uri("/api/cards/id-delver/tournaments")).hasStatusOk().bodyJson()
            .isLenientlyEqualTo(
                """
                {"since": "2026-11-04",
                 "formats": [{"format": "pauper", "deckCount": 4, "decksWithCard": 3, "share": 0.750, "avgCopies": 3.3, "mainboardShare": 0.80}]}
                """.trimIndent(),
            )
    }

    @Test
    fun `a card's tournaments list the newest decks, best rank first within an event`() {
        val body = assertThat(mvc.get().uri("/api/cards/oracle-delver/tournaments")).bodyJson()

        body.extractingPath("$.decks[*].id").isEqualTo(listOf(deckIds["third"], deckIds["league"], deckIds["sideboard"]).map { it!!.toInt() })
        body.isLenientlyEqualTo(
            """
            {"decks": [{"event": "Pauper Challenge 32", "eventType": "challenge", "format": "pauper", "playedOn": "2026-11-30",
                        "players": 50, "placement": 3, "record": null, "copies": 4},
                       {"event": "Pauper League", "players": null, "placement": null, "record": "5-0", "copies": 4},
                       {"copies": 2}]}
            """.trimIndent(),
        )
    }

    @Test
    fun `a card played in several formats lists the most played first`() {
        assertThat(mvc.get().uri("/api/cards/id-counterspell/tournaments")).bodyJson()
            .extractingPath("$.formats[*].format").isEqualTo(listOf("modern", "pauper"))
    }

    @Test
    fun `a card nobody plays has empty lists, and an unknown card is a 404`() {
        jdbc.update("INSERT INTO cached_cards (id, oracle_id, name, color_identity, legalities) VALUES ('id-lotus', 'oracle-lotus', 'Black Lotus', '[]', '{}')")

        assertThat(mvc.get().uri("/api/cards/id-lotus/tournaments")).hasStatusOk().bodyJson()
            .isLenientlyEqualTo("""{"formats": [], "decks": []}""")
        assertThat(mvc.get().uri("/api/cards/nope/tournaments")).hasStatus(HttpStatus.NOT_FOUND)
    }

    @Test
    fun `a deck comes with its event and its cards, with the Portuguese name and price, main deck first`() {
        assertThat(mvc.get().uri("/api/decks/${deckIds["league"]}")).hasStatusOk().bodyJson()
            .isStrictlyEqualTo(
                """
                {"id": ${deckIds["league"]}, "placement": null, "record": "5-0", "incomplete": false,
                 "event": {"name": "Pauper League", "eventType": "league", "format": "pauper", "playedOn": "2026-11-25", "players": null,
                           "source": "mtgo", "url": "https://www.mtgo.com/decklist/11345_2026-11-25"},
                 "cards": [
                   {"id": "id-island", "name": "Island", "printedName": null, "typeLine": "Basic Land — Island", "manaCost": null, "cmc": 0.00,
                    "imageUrl": "https://cards.scryfall.io/normal/island.jpg", "quantity": 17, "sideboard": false, "priceUsd": null, "priceBrl": null},
                   {"id": "id-delver", "name": "Delver of Secrets // Insectile Aberration", "printedName": null,
                    "typeLine": "Creature — Human Wizard // Creature — Human Insect", "manaCost": "{U}", "cmc": 1.00,
                    "imageUrl": "https://cards.scryfall.io/normal/delver.jpg", "quantity": 4, "sideboard": false, "priceUsd": 0.33, "priceBrl": 1.82},
                   {"id": "id-counterspell", "name": "Counterspell", "printedName": "Contramágica", "typeLine": "Instant", "manaCost": "{U}{U}", "cmc": 2.00,
                    "imageUrl": "https://cards.scryfall.io/normal/counterspell.jpg", "quantity": 1, "sideboard": true, "priceUsd": 2.00, "priceBrl": 11.00}
                 ],
                 "totalUsd": 3.32, "totalBrl": 18.26, "cardsWithoutPrice": 1,
                 "exchangeRate": {"date": "2026-11-30", "usdBrl": 5.5000}}
                """.trimIndent(),
            )
    }

    @Test
    fun `an unknown deck is a 404`() {
        assertThat(mvc.get().uri("/api/decks/999999999")).hasStatus(HttpStatus.NOT_FOUND)
        assertThat(mvc.get().uri("/api/decks/abc")).hasStatus(HttpStatus.BAD_REQUEST)
    }

    private fun card(key: String, name: String, typeLine: String, manaCost: String?, cmc: Int, priceUsd: String?) = jdbc.update(
        """
        INSERT INTO cached_cards (id, oracle_id, name, type_line, mana_cost, cmc, image_url, price_usd, color_identity, legalities)
        VALUES (?, ?, ?, ?, ?, ?, ?, ?::numeric, '[]', '{}')
        """.trimIndent(),
        "id-$key", "oracle-$key", name, typeLine, manaCost, cmc, "https://cards.scryfall.io/normal/$key.jpg", priceUsd,
    )

    private fun event(sourceId: String, name: String, type: String, format: String, day: String, players: Int?) = jdbc.queryForObject(
        """
        INSERT INTO tournaments (source, source_id, name, event_type, format, played_on, players, url)
        VALUES ('mtgo', ?, ?, ?, ?, ?::date, ?, ?) RETURNING id
        """.trimIndent(),
        Long::class.java,
        sourceId, name, type, format, day, players, "https://www.mtgo.com/decklist/$sourceId",
    )!!

    private fun deck(
        key: String,
        event: Long,
        placement: Int? = null,
        record: String? = null,
        cards: List<Pair<String, Int>>,
        side: List<Pair<String, Int>> = emptyList(),
    ) {
        val id = jdbc.queryForObject(
            "INSERT INTO decks (tournament_id, placement, record) VALUES (?, ?, ?) RETURNING id",
            Long::class.java, event, placement, record,
        )!!
        deckIds[key] = id
        (cards.map { it to false } + side.map { it to true }).forEach { (card, sideboard) ->
            jdbc.update(
                "INSERT INTO deck_cards (deck_id, oracle_id, sideboard, quantity) VALUES (?, ?, ?, ?)",
                id, "oracle-${card.first}", sideboard, card.second,
            )
        }
    }

    @TestConfiguration
    class Config {
        @Bean
        @Primary
        fun fixedClock(): Clock = Clock.fixed(Instant.parse("2026-12-01T12:00:00Z"), ZoneOffset.UTC)
    }
}
