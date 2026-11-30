package com.victor.mtgcardsearch.card.api

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.card.domain.CardFace
import jakarta.persistence.EntityManager
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.entry
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.Clock
import java.time.LocalDate
import java.time.ZoneOffset

/** The REST API end to end (MockMvc → services → test database), rolled back after each test. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CardApiTests(
    @Autowired private val mvc: MockMvcTester,
    @Autowired private val em: EntityManager,
) {
    @BeforeEach
    fun seed() {
        val bolt = card("bolt", "Lightning Bolt", "{R}", 1, "Instant", "Lightning Bolt deals 3 damage to any target.",
            "R", "common", mapOf("modern" to "legal", "standard" to "not_legal"), "1.50", "1993-08-05")
        val counterspell = card("counterspell", "Counterspell", "{U}{U}", 2, "Instant", "Counter target spell.",
            "U", "uncommon", mapOf("modern" to "not_legal", "pauper" to "legal"), "1.00", "1993-08-05")
        val delver = card("delver", "Delver of Secrets // Insectile Aberration", "{U}", 1,
            "Creature — Human Wizard // Creature — Human Insect", "Look at the top card.\n//\nFlying",
            "U", "common", mapOf("pauper" to "legal", "modern" to "legal"), "0.33", "2011-09-30", layout = "transform")
        delver.addFace(CardFace(0, "Delver of Secrets", manaCost = "{U}", power = "1", toughness = "1"))
        delver.addFace(CardFace(1, "Insectile Aberration", power = "3", toughness = "2", colorIndicator = listOf("U")))
        listOf(bolt, counterspell, delver).forEach(em::persist)
        em.flush()
        // Business days only, and none yet for today (before the closing bulletin): 2026-10-03/04 are a weekend
        em.createNativeQuery(
            "INSERT INTO exchange_rates (rate_date, usd_brl) VALUES ('2026-10-02', 5.0000), ('2026-10-05', 5.2000), ('2026-10-06', 5.5000)",
        ).executeUpdate()
        em.createNativeQuery(
            """
            INSERT INTO card_translations (oracle_id, lang, printed_name, printed_type_line, printed_text, image_url, artist, set_code, released_at)
            VALUES ('bolt-oracle', 'pt', 'Raio', 'Mágica Instantânea', 'Raio causa 3 pontos de dano a qualquer alvo.',
                'https://img.test/raio.jpg', 'Outro Artista', 'clb', DATE '2022-06-10')
            """.trimIndent(),
        ).executeUpdate()
        // As the sync stores it: faces out of order are fine, and a placeholder image is null
        em.createNativeQuery(
            """
            INSERT INTO card_translations (oracle_id, lang, printed_name, printed_text, faces, set_code)
            VALUES ('delver-oracle', 'pt', 'Investigador de Segredos // Aberração Insetídea', 'Olhe o card do topo.\n//\nVoar', CAST(:faces AS jsonb), 'isd')
            """.trimIndent(),
        ).setParameter(
            "faces",
            """[{"faceIndex": 1, "printedName": "Aberração Insetídea", "printedTypeLine": "Criatura — Humano Inseto", "printedText": "Voar", "imageUrl": "https://img.test/verso.jpg"},
                {"faceIndex": 0, "printedName": "Investigador de Segredos", "printedTypeLine": "Criatura — Humano Mago", "printedText": "Olhe o card do topo.", "imageUrl": null}]""",
        ).executeUpdate()
        // Positions as the sync numbers them, in the file's order: a later ruling can come first in the file
        em.createNativeQuery(
            """
            INSERT INTO card_rulings (oracle_id, position, published_at, comment) VALUES
                ('delver-oracle', 0, DATE '2021-09-24', 'The mana value of a transforming card is the mana value of its front face.'),
                ('delver-oracle', 1, DATE '2011-09-22', 'You may reveal the card even if it isn''t an instant or sorcery card.'),
                ('delver-oracle', 2, DATE '2011-09-22', 'The revealed card stays on top of your library.')
            """.trimIndent(),
        ).executeUpdate()
        // Printings as the printings sync stores them (proposal 015): the representative one, a newer one with an
        // image per face and a promo without price; the MID one also came out in Portuguese
        em.createNativeQuery(
            """
            INSERT INTO card_printings (id, oracle_id, set_code, set_name, collector_number, lang, released_at, rarity,
                                        image_url, faces, artist, price_usd) VALUES
                ('delver-id', 'delver-oracle', 'tst', 'Test Set', '51', 'en', DATE '2011-09-30', 'common',
                 'https://img.test/delver.jpg', NULL, 'Test Artist', 0.33),
                ('delver-mid', 'delver-oracle', 'mid', 'Innistrad: Midnight Hunt', '47', 'en', DATE '2021-09-24', 'uncommon',
                 'https://img.test/mid-front.jpg',
                 CAST('[{"faceIndex": 1, "imageUrl": "https://img.test/mid-back.jpg", "artist": "Back Artist"},
                        {"faceIndex": 0, "imageUrl": "https://img.test/mid-front.jpg", "artist": "Front Artist"}]' AS jsonb),
                 'Front Artist', 0.28),
                ('delver-promo', 'delver-oracle', 'pmid', 'Midnight Hunt Promos', '47s', 'en', DATE '2021-09-24', 'uncommon',
                 'https://img.test/promo.jpg', NULL, 'Front Artist', NULL)
            """.trimIndent(),
        ).executeUpdate()
        em.createNativeQuery("UPDATE card_translations SET printings = '{mid:47,isd:51}' WHERE oracle_id = 'delver-oracle'").executeUpdate()
    }

    // ─── autocomplete ───────────────────────────────────────

    @Test
    fun `autocomplete returns ids, names, type lines, mana costs and the Portuguese name`() {
        assertThat(mvc.get().uri("/api/cards/autocomplete?q=light")).hasStatusOk().bodyJson().isStrictlyEqualTo(
            """[{"id": "bolt-id", "name": "Lightning Bolt", "typeLine": "Instant", "manaCost": "{R}", "printedName": "Raio", "matchedLang": "en"}]""",
        )
        assertThat(mvc.get().uri("/api/cards/autocomplete?q=raio")).hasStatusOk().bodyJson().isStrictlyEqualTo(
            """[{"id": "bolt-id", "name": "Lightning Bolt", "typeLine": "Instant", "manaCost": "{R}", "printedName": "Raio", "matchedLang": "pt"}]""",
        )
    }

    @Test
    fun `autocomplete requires q`() {
        assertThat(mvc.get().uri("/api/cards/autocomplete")).hasStatus(HttpStatus.BAD_REQUEST)
    }

    // ─── search ─────────────────────────────────────────────

    @Test
    fun `search returns a page with summaries`() {
        assertThat(mvc.get().uri("/api/cards/search?q=lightnin bolt&size=5")).hasStatusOk().bodyJson().isLenientlyEqualTo(
            """
            {
              "page": 0, "size": 5, "totalElements": 1, "totalPages": 1,
              "content": [{
                "id": "bolt-id", "name": "Lightning Bolt", "layout": "normal", "manaCost": "{R}", "typeLine": "Instant",
                "cmc": 1.00,
                "colors": ["R"], "rarity": "common", "setCode": "tst", "releasedAt": "1993-08-05",
                "imageUrl": "https://img.test/bolt.jpg", "artist": "Test Artist", "priceUsd": 1.50, "priceBrl": 8.25,
                "printedName": "Raio"
              }]
            }
            """,
        )
    }

    @Test
    fun `search combines filters from query params, repeated or comma separated`() {
        assertThat(mvc.get().uri("/api/cards/search?colors=U&colors=R&colorMatch=at_most&format=modern&sort=price&dir=desc"))
            .hasStatusOk().bodyJson().extractingPath("$.content[*].name")
            .isEqualTo(listOf("Lightning Bolt", "Delver of Secrets // Insectile Aberration"))
        assertThat(mvc.get().uri("/api/cards/search?identity=U,R&rarity=common,uncommon&type=instant"))
            .hasStatusOk().bodyJson().extractingPath("$.content[*].name").isEqualTo(listOf("Counterspell", "Lightning Bolt"))
        assertThat(mvc.get().uri("/api/cards/search").param("text", "\"3 damage\""))
            .hasStatusOk().bodyJson().extractingPath("$.content[*].name").isEqualTo(listOf("Lightning Bolt"))
    }

    @Test
    fun `search converts each price at the newest rate, rounded to cents`() {
        assertThat(mvc.get().uri("/api/cards/search")).hasStatusOk().bodyJson().extractingPath("$.content[*].priceBrl")
            .isEqualTo(listOf(5.50, 1.82, 8.25)) // Counterspell 1.00, Delver 0.33 (1.815), Bolt 1.50 × 5.5
    }

    @Test
    fun `search without an exchange rate has no price in reais`() {
        em.createNativeQuery("DELETE FROM exchange_rates").executeUpdate()

        assertThat(mvc.get().uri("/api/cards/search")).hasStatusOk().bodyJson().extractingPath("$.content[*].priceBrl")
            .isEqualTo(listOf(null, null, null))
    }

    @Test
    fun `search without params lists every card by name`() {
        assertThat(mvc.get().uri("/api/cards/search?size=2&page=1")).hasStatusOk().bodyJson().isLenientlyEqualTo(
            """{"page": 1, "size": 2, "totalElements": 3, "totalPages": 2, "content": [{"name": "Lightning Bolt"}]}""",
        )
    }

    // ─── detail ─────────────────────────────────────────────

    @Test
    fun `detail returns the card with faces and legalities`() {
        assertThat(mvc.get().uri("/api/cards/delver-id")).hasStatusOk().bodyJson().isLenientlyEqualTo(
            """
            {
              "id": "delver-id", "oracleId": "delver-oracle", "layout": "transform", "colorIdentity": ["U"],
              "artist": "Test Artist", "priceUsd": 0.33, "priceBrl": 1.82, "releasedAt": "2011-09-30",
              "exchangeRate": {"date": "2026-10-06", "usdBrl": 5.5000},
              "legalities": {"modern": "legal", "pauper": "legal"},
              "faces": [
                {"index": 0, "name": "Delver of Secrets", "manaCost": "{U}", "power": "1", "toughness": "1"},
                {"index": 1, "name": "Insectile Aberration", "power": "3", "toughness": "2", "colorIndicator": ["U"]}
              ]
            }
            """,
        )
    }

    @Test
    fun `detail lists the legalities by popularity in Brazil`() {
        assertThat(mvc.get().uri("/api/cards/delver-id")).hasStatusOk().bodyJson().extractingPath("$.legalities")
            .asMap().containsExactly(entry("pauper", "legal"), entry("modern", "legal"))
    }

    @Test
    fun `detail brings the Portuguese translation of a single-faced card`() {
        assertThat(mvc.get().uri("/api/cards/bolt-id")).hasStatusOk().bodyJson().extractingPath("$.translations").isEqualTo(
            mapOf(
                "pt" to mapOf(
                    "printedName" to "Raio", "printedTypeLine" to "Mágica Instantânea",
                    "printedText" to "Raio causa 3 pontos de dano a qualquer alvo.", "faces" to emptyList<Any>(),
                    "imageUrl" to "https://img.test/raio.jpg", "artist" to "Outro Artista", "setCode" to "clb", "releasedAt" to "2022-06-10",
                ),
            ),
        )
    }

    @Test
    fun `detail brings each translated face in face order`() {
        assertThat(mvc.get().uri("/api/cards/delver-id")).hasStatusOk().bodyJson().isLenientlyEqualTo(
            """
            {
              "translations": {"pt": {
                "printedName": "Investigador de Segredos // Aberração Insetídea", "printedTypeLine": null, "imageUrl": null, "setCode": "isd",
                "faces": [
                  {"index": 0, "printedName": "Investigador de Segredos", "printedTypeLine": "Criatura — Humano Mago", "printedText": "Olhe o card do topo.", "imageUrl": null},
                  {"index": 1, "printedName": "Aberração Insetídea", "printedTypeLine": "Criatura — Humano Inseto", "printedText": "Voar", "imageUrl": "https://img.test/verso.jpg"}
                ]
              }}
            }
            """,
        )
    }

    @Test
    fun `detail of a card never printed in Portuguese has no translations`() {
        assertThat(mvc.get().uri("/api/cards/counterspell-id")).hasStatusOk().bodyJson().extractingPath("$.translations").isEqualTo(emptyMap<String, Any>())
    }

    @Test
    fun `detail by oracle id keeps the translation`() {
        assertThat(mvc.get().uri("/api/cards/bolt-oracle")).hasStatusOk().bodyJson().extractingPath("$.translations.pt.printedName").isEqualTo("Raio")
    }

    @Test
    fun `detail brings the rulings oldest first, in Scryfall's order on the same day`() {
        assertThat(mvc.get().uri("/api/cards/delver-id")).hasStatusOk().bodyJson().extractingPath("$.rulings").isEqualTo(
            listOf(
                mapOf("publishedAt" to "2011-09-22", "comment" to "You may reveal the card even if it isn't an instant or sorcery card."),
                mapOf("publishedAt" to "2011-09-22", "comment" to "The revealed card stays on top of your library."),
                mapOf("publishedAt" to "2021-09-24", "comment" to "The mana value of a transforming card is the mana value of its front face."),
            ),
        )
    }

    @Test
    fun `detail of a card without rulings has an empty list`() {
        assertThat(mvc.get().uri("/api/cards/bolt-id")).hasStatusOk().bodyJson().extractingPath("$.rulings").isEqualTo(emptyList<Any>())
    }

    @Test
    fun `detail by oracle id keeps the rulings`() {
        assertThat(mvc.get().uri("/api/cards/delver-oracle")).hasStatusOk().bodyJson().extractingPath("$.rulings[*].publishedAt")
            .isEqualTo(listOf("2011-09-22", "2011-09-22", "2021-09-24"))
    }

    @Test
    fun `detail without an exchange rate has no price in reais`() {
        em.createNativeQuery("DELETE FROM exchange_rates").executeUpdate()

        assertThat(mvc.get().uri("/api/cards/bolt-id")).hasStatusOk().bodyJson().isLenientlyEqualTo(
            """{"priceUsd": 1.50, "priceBrl": null, "exchangeRate": null}""",
        )
    }

    @Test
    fun `detail accepts the oracle id`() {
        assertThat(mvc.get().uri("/api/cards/bolt-oracle")).hasStatusOk().bodyJson().extractingPath("$.id").isEqualTo("bolt-id")
    }

    // ─── printings (proposal 015) ───────────────────────────

    @Test
    fun `detail counts the printings and names the representative one's set`() {
        assertThat(mvc.get().uri("/api/cards/delver-id")).hasStatusOk().bodyJson()
            .isLenientlyEqualTo("""{"printingsCount": 3, "setCode": "tst", "setName": "Test Set"}""")
        assertThat(mvc.get().uri("/api/cards/bolt-id")).hasStatusOk().bodyJson()
            .isLenientlyEqualTo("""{"printingsCount": 0, "setName": null}""")
    }

    @Test
    fun `printings come newest first, with the representative and the Portuguese ones marked`() {
        assertThat(mvc.get().uri("/api/cards/delver-id/printings")).hasStatusOk().bodyJson().isStrictlyEqualTo(
            """
            [
              {"id": "delver-mid", "setCode": "mid", "setName": "Innistrad: Midnight Hunt", "collectorNumber": "47", "lang": "en",
               "releasedAt": "2021-09-24", "rarity": "uncommon", "imageUrl": "https://img.test/mid-front.jpg",
               "faces": [{"index": 0, "imageUrl": "https://img.test/mid-front.jpg", "artist": "Front Artist"},
                         {"index": 1, "imageUrl": "https://img.test/mid-back.jpg", "artist": "Back Artist"}],
               "artist": "Front Artist", "priceUsd": 0.28, "priceBrl": 1.54, "inPortuguese": true, "representative": false},
              {"id": "delver-promo", "setCode": "pmid", "setName": "Midnight Hunt Promos", "collectorNumber": "47s", "lang": "en",
               "releasedAt": "2021-09-24", "rarity": "uncommon", "imageUrl": "https://img.test/promo.jpg", "faces": [],
               "artist": "Front Artist", "priceUsd": null, "priceBrl": null, "inPortuguese": false, "representative": false},
              {"id": "delver-id", "setCode": "tst", "setName": "Test Set", "collectorNumber": "51", "lang": "en",
               "releasedAt": "2011-09-30", "rarity": "common", "imageUrl": "https://img.test/delver.jpg", "faces": [],
               "artist": "Test Artist", "priceUsd": 0.33, "priceBrl": 1.82, "inPortuguese": false, "representative": true}
            ]
            """.trimIndent(),
        )
    }

    @Test
    fun `printings accept the oracle id`() {
        assertThat(mvc.get().uri("/api/cards/delver-oracle/printings")).hasStatusOk().bodyJson()
            .extractingPath("$[*].id").isEqualTo(listOf("delver-mid", "delver-promo", "delver-id"))
    }

    @Test
    fun `printings of a card without any are empty, and of an unknown card 404`() {
        assertThat(mvc.get().uri("/api/cards/bolt-id/printings")).hasStatusOk().bodyJson().isEqualTo("[]")
        assertThat(mvc.get().uri("/api/cards/missing/printings")).hasStatus(HttpStatus.NOT_FOUND)
    }

    @Test
    fun `detail of an unknown card is 404`() {
        assertThat(mvc.get().uri("/api/cards/missing")).hasStatus(HttpStatus.NOT_FOUND)
    }

    private fun card(
        slug: String, name: String, manaCost: String, cmc: Int, typeLine: String, text: String, color: String,
        rarity: String, legalities: Map<String, String>, price: String, released: String, layout: String = "normal",
    ) = CachedCard(
        id = "$slug-id", oracleId = "$slug-oracle", name = name, layout = layout, manaCost = manaCost,
        cmc = BigDecimal(cmc).setScale(2), typeLine = typeLine, oracleText = text, colors = listOf(color),
        colorIdentity = listOf(color), rarity = rarity, setCode = "tst", releasedAt = LocalDate.parse(released),
        imageUrl = "https://img.test/$slug.jpg", artist = "Test Artist", priceUsd = BigDecimal(price), legalities = legalities,
    )

    @TestConfiguration
    class FixedClock {
        @Bean
        @Primary
        fun fixedClock(): Clock = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC).plusSeconds(3600), ZoneOffset.UTC)
    }

    private companion object {
        val TODAY: LocalDate = LocalDate.of(2026, 10, 7)
    }
}
