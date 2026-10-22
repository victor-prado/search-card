package com.victor.mtgcardsearch

import com.victor.mtgcardsearch.sync.service.ScryfallSyncService
import com.victor.mtgcardsearch.sync.service.ScryfallSyncServiceTests
import com.victor.mtgcardsearch.sync.service.ScryfallSyncServiceTests.FakeScryfallClient
import com.victor.mtgcardsearch.sync.service.SyncResult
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
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.ZoneOffset

/**
 * The whole pipeline: a sync of real Scryfall objects (fake client, sample bulk files) followed by the
 * REST API reading what it wrote. Covers every multi-face layout the detail screen draws differently —
 * transform, modal DFC, battle, flip, split (2 and 5 parts), adventure, meld. Rolled back after each test.
 */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(ScryfallSyncServiceTests.Config::class)
class CatalogEndToEndTests(
    @Autowired private val mvc: MockMvcTester,
    @Autowired private val sync: ScryfallSyncService,
    @Autowired private val scryfall: FakeScryfallClient,
) {
    @BeforeEach
    fun syncCatalog() {
        scryfall.reset()
        scryfall.bulkFiles = listOf(ScryfallSyncServiceTests.SAMPLE, "oracle-cards-layouts.jsonl")
        val result = sync.sync() as SyncResult.Completed
        assertThat(result.cardsUpserted).isEqualTo(10)
    }

    // ─── search finds cards by any face ─────────────────────

    @Test
    fun `autocomplete puts a card whose face is named exactly like the query first`() {
        assertThat(mvc.get().uri("/api/cards/autocomplete?q=stomp")).hasStatusOk().bodyJson()
            .extractingPath("$[0].name").isEqualTo("Bonecrusher Giant // Stomp")
        assertThat(mvc.get().uri("/api/cards/autocomplete?q=tok-tok")).hasStatusOk().bodyJson()
            .extractingPath("$[0].name").isEqualTo("Akki Lavarunner // Tok-Tok, Volcano Born")
        assertThat(mvc.get().uri("/api/cards/autocomplete?q=insectile aberation")).hasStatusOk().bodyJson()
            .extractingPath("$[0].name").isEqualTo("Delver of Secrets // Insectile Aberration")
    }

    @Test
    fun `search by name ranks an exact face above names that merely contain the word`() {
        assertThat(mvc.get().uri("/api/cards/search?q=why")).hasStatusOk().bodyJson()
            .extractingPath("$.content[0].name").isEqualTo("Who // What // When // Where // Why")
    }

    @Test
    fun `text, type and color filters see the back faces`() {
        // "Draw a card." is only on Ice; Tibalt's type and red color only on the back of Valki
        assertThat(mvc.get().uri("/api/cards/search").param("text", "\"draw a card\"")).hasStatusOk().bodyJson()
            .extractingPath("$.content[*].name").isEqualTo(listOf("Fire // Ice"))
        assertThat(mvc.get().uri("/api/cards/search?type=planeswalker")).hasStatusOk().bodyJson()
            .extractingPath("$.content[*].name").isEqualTo(listOf("Valki, God of Lies // Tibalt, Cosmic Impostor"))
        assertThat(mvc.get().uri("/api/cards/search?colors=B,R&colorMatch=exact")).hasStatusOk().bodyJson()
            .extractingPath("$.content[*].name").isEqualTo(listOf("Valki, God of Lies // Tibalt, Cosmic Impostor"))
        assertThat(mvc.get().uri("/api/cards/search?type=battle")).hasStatusOk().bodyJson()
            .extractingPath("$.content[*].layout").isEqualTo(listOf("transform"))
    }

    // ─── detail of each layout ──────────────────────────────

    @Test
    fun `modal DFC has a front and a back, each with its own image, cost and stats`() {
        assertThat(mvc.get().uri("/api/cards/$VALKI")).hasStatusOk().bodyJson().isLenientlyEqualTo(
            """
            {
              "layout": "modal_dfc", "manaCost": "{1}{B} // {5}{B}{R}", "cmc": 2.00, "colors": ["B", "R"],
              "faces": [
                {"index": 0, "name": "Valki, God of Lies", "manaCost": "{1}{B}", "power": "2", "toughness": "1", "colors": ["B"]},
                {"index": 1, "name": "Tibalt, Cosmic Impostor", "manaCost": "{5}{B}{R}", "loyalty": "5", "colors": ["B", "R"]}
              ]
            }
            """,
        )
        assertThat(mvc.get().uri("/api/cards/$VALKI")).bodyJson().extractingPath("$.faces[*].imageUrl").asArray()
            .hasSize(2).doesNotContainNull().doesNotHaveDuplicates()
    }

    @Test
    fun `battle keeps defense on the front and the color indicator on the back`() {
        assertThat(mvc.get().uri("/api/cards/$INVASION")).hasStatusOk().bodyJson().isLenientlyEqualTo(
            """
            {
              "layout": "transform", "typeLine": "Battle — Siege // Creature — Elemental",
              "faces": [
                {"index": 0, "name": "Invasion of Zendikar", "manaCost": "{3}{G}", "defense": "3"},
                {"index": 1, "name": "Awakened Skyclave", "power": "4", "toughness": "4", "colorIndicator": ["G"]}
              ]
            }
            """,
        )
    }

    @Test
    fun `flip card shares one image between its two halves`() {
        val detail = mvc.get().uri("/api/cards/$AKKI")
        assertThat(detail).hasStatusOk().bodyJson().isLenientlyEqualTo(
            """
            {
              "layout": "flip", "manaCost": "{3}{R}",
              "faces": [
                {"index": 0, "name": "Akki Lavarunner", "power": "1", "toughness": "1"},
                {"index": 1, "name": "Tok-Tok, Volcano Born", "power": "2", "toughness": "2"}
              ]
            }
            """,
        )
        assertThat(detail).bodyJson().extractingPath("$.imageUrl").isNotNull()
        assertThat(detail).bodyJson().extractingPath("$.faces[*].imageUrl").asArray().containsOnlyNulls()
    }

    @Test
    fun `five-part split card keeps all five faces in order`() {
        val detail = mvc.get().uri("/api/cards/$WHO")
        assertThat(detail).hasStatusOk().bodyJson().extractingPath("$.faces[*].name")
            .isEqualTo(listOf("Who", "What", "When", "Where", "Why"))
        assertThat(detail).bodyJson().extractingPath("$.faces[*].manaCost")
            .isEqualTo(listOf("{X}{W}", "{2}{R}", "{2}{U}", "{3}{B}", "{1}{G}"))
    }

    @Test
    fun `meld card is a single card with no faces`() {
        assertThat(mvc.get().uri("/api/cards/$BRUNA")).hasStatusOk().bodyJson().isLenientlyEqualTo(
            """{"name": "Bruna, the Fading Light", "layout": "meld", "manaCost": "{5}{W}{W}", "faces": []}""",
        )
    }

    @Test
    fun `adventure card has the creature first and the adventure second`() {
        assertThat(mvc.get().uri("/api/cards/$BONECRUSHER")).hasStatusOk().bodyJson().extractingPath("$.faces[*].typeLine")
            .isEqualTo(listOf("Creature — Giant", "Instant — Adventure"))
    }

    // ─── price trend ────────────────────────────────────────

    @Test
    fun `the sync's price snapshot is the card's trend, by id or oracle id`() {
        assertThat(mvc.get().uri("/api/cards/$VALKI/prices")).hasStatusOk().bodyJson()
            .isStrictlyEqualTo("""[{"date": "2026-10-07", "priceUsd": 3.15, "priceBrl": null}]""") // no exchange rate synced
        assertThat(mvc.get().uri("/api/cards/$VALKI_ORACLE/prices")).hasStatusOk().bodyJson()
            .extractingPath("$.length()").isEqualTo(1)
    }

    @TestConfiguration
    class FixedClock {
        @Bean
        @Primary
        fun fixedClock(): Clock = Clock.fixed(ScryfallSyncServiceTests.UPDATED_AT.toInstant().plusSeconds(3600), ZoneOffset.UTC)
    }

    private companion object {
        const val VALKI = "ea7e4c65-b4c4-4795-9475-3cba71c50ea5"
        const val VALKI_ORACLE = "907ae517-22d5-4ac7-bc3a-3f4d5eaeeb57"
        const val AKKI = "6ee6cd34-c117-4d7e-97d1-8f8464bfaac8"
        const val BRUNA = "6fccdb60-5fce-4a6e-a709-b986f9a4b653"
        const val INVASION = "8fed056f-a8f5-41ec-a7d2-a80a238872d1"
        const val WHO = "fea4a077-718b-44af-87be-90df61aab643"
        const val BONECRUSHER = "b5b71cd2-de35-451f-b16e-2e3936169407"
    }
}
