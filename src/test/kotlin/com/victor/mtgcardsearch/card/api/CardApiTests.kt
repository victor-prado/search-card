package com.victor.mtgcardsearch.card.api

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.card.domain.CardFace
import com.victor.mtgcardsearch.price.domain.PriceHistory
import jakarta.persistence.EntityManager
import org.assertj.core.api.Assertions.assertThat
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
        (0L..9L).forEach { em.persist(PriceHistory(bolt, TODAY.minusDays(it), BigDecimal("1.50"))) }
        em.flush()
        em.createNativeQuery("INSERT INTO card_translations (oracle_id, lang, printed_name) SELECT oracle_id, 'pt', 'Raio' FROM cached_cards WHERE id = 'bolt-id'")
            .executeUpdate()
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
                "imageUrl": "https://img.test/bolt.jpg", "artist": "Test Artist", "priceUsd": 1.50, "printedName": "Raio"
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
              "artist": "Test Artist", "priceUsd": 0.33, "releasedAt": "2011-09-30",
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
    fun `detail accepts the oracle id`() {
        assertThat(mvc.get().uri("/api/cards/bolt-oracle")).hasStatusOk().bodyJson().extractingPath("$.id").isEqualTo("bolt-id")
    }

    @Test
    fun `detail of an unknown card is 404`() {
        assertThat(mvc.get().uri("/api/cards/missing")).hasStatus(HttpStatus.NOT_FOUND)
    }

    // ─── prices ─────────────────────────────────────────────

    @Test
    fun `prices returns the trend, oldest first`() {
        val result = mvc.get().uri("/api/cards/bolt-id/prices?days=3")
        assertThat(result).hasStatusOk().bodyJson().isStrictlyEqualTo(
            """
            [
              {"date": "2026-10-05", "priceUsd": 1.50},
              {"date": "2026-10-06", "priceUsd": 1.50},
              {"date": "2026-10-07", "priceUsd": 1.50}
            ]
            """,
        )
        assertThat(mvc.get().uri("/api/cards/bolt-id/prices")).hasStatusOk().bodyJson().extractingPath("$.length()").isEqualTo(10)
    }

    @Test
    fun `prices of a card without history is an empty list`() {
        assertThat(mvc.get().uri("/api/cards/counterspell-id/prices")).hasStatusOk().bodyJson().isStrictlyEqualTo("[]")
    }

    @Test
    fun `prices of an unknown card is 404`() {
        assertThat(mvc.get().uri("/api/cards/missing/prices")).hasStatus(HttpStatus.NOT_FOUND)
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
