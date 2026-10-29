package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.BulkDataEntry
import com.victor.mtgcardsearch.sync.client.ScryfallApiException
import com.victor.mtgcardsearch.sync.client.ScryfallClient
import com.victor.mtgcardsearch.sync.client.ScryfallProperties
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional
import org.springframework.web.client.RestClient
import java.io.InputStream
import java.time.OffsetDateTime
import java.time.ZoneOffset

/**
 * Syncs the sample catalog, then the rulings from a sample Rulings file (hand-written lines in the shape of the
 * real ones: Wizards rulings of catalog cards, one by Scryfall and one of a card outside the catalog). Each test
 * rolls back.
 */
@SpringBootTest
@Transactional
class RulingsSyncServiceTests(
    @Autowired private val catalogSync: ScryfallSyncService,
    @Autowired private val sync: RulingsSyncService,
    @Autowired private val scryfall: FakeScryfallClient,
    @Autowired private val jdbc: JdbcTemplate,
) {
    @BeforeEach
    fun resetFake() = scryfall.reset()

    @Test
    fun `keeps the Wizards rulings of catalog cards, in the order of the file`() {
        catalogSync.sync()

        val result = sync.sync() as RulingsSyncResult.Completed

        assertThat(result.cards).isEqualTo(2)
        assertThat(result.rulings).isEqualTo(4)
        assertThat(result.read).isEqualTo(6)
        assertThat(
            jdbc.queryForList(
                """
                SELECT c.name, r.position, r.published_at::text AS published_at, r.comment FROM card_rulings r
                JOIN cached_cards c ON c.oracle_id = r.oracle_id ORDER BY c.name, r.position
                """.trimIndent(),
            ),
        ).containsExactly(
            ruling("Delver of Secrets // Insectile Aberration", 0, "2011-09-22", "You may reveal the card even if it isn't an instant or sorcery card."),
            ruling("Delver of Secrets // Insectile Aberration", 1, "2011-09-22", "The revealed card stays on top of your library."),
            ruling("Delver of Secrets // Insectile Aberration", 2, "2021-09-24", "The mana value of a transforming double-faced card is the mana value of its front face."),
            ruling("Fire // Ice", 0, "2017-04-18", "Fire // Ice is both red and blue."),
        )
        assertThat(jdbc.queryForList("SELECT status, cards_upserted, cards_skipped FROM sync_runs WHERE kind = 'rulings'"))
            .singleElement().isEqualTo(mapOf("status" to "SUCCESS", "cards_upserted" to 2, "cards_skipped" to 2))
    }

    @Test
    fun `replaces the whole table on the next sync`() {
        catalogSync.sync()
        sync.sync()
        scryfall.rulings = { it.lines().filter { line -> "Fire // Ice" in line }.joinToString("\n") }

        val result = sync.sync(force = true) as RulingsSyncResult.Completed

        assertThat(result.rulings).isEqualTo(1)
        assertThat(jdbc.queryForList("SELECT comment FROM card_rulings", String::class.java))
            .containsExactly("Fire // Ice is both red and blue.")
    }

    @Test
    fun `skips the download while the file is unchanged, unless forced`() {
        catalogSync.sync()
        sync.sync()
        scryfall.downloads = 0

        assertThat(sync.sync()).isEqualTo(RulingsSyncResult.Unchanged)
        assertThat(scryfall.downloads).isZero()

        assertThat(sync.sync(force = true)).isInstanceOf(RulingsSyncResult.Completed::class.java)
        scryfall.rulingsUpdatedAt = UPDATED_AT.plusDays(1)
        assertThat(sync.sync()).isInstanceOf(RulingsSyncResult.Completed::class.java)
        assertThat(scryfall.downloads).isEqualTo(2)
        assertThat(jdbc.queryForObject("SELECT count(*) FROM card_rulings", Int::class.java)).isEqualTo(4)
    }

    @Test
    fun `keeps the catalog skip check apart from the rulings`() {
        catalogSync.sync()
        scryfall.rulingsUpdatedAt = UPDATED_AT.plusDays(3)
        sync.sync()

        assertThat(catalogSync.sync()).isEqualTo(SyncResult.Unchanged)
    }

    @Test
    fun `waits for the catalog`() {
        assertThat(sync.sync()).isEqualTo(RulingsSyncResult.EmptyCatalog)
        assertThat(scryfall.downloads).isZero()
    }

    @Test
    fun `records a failed run, keeping the catalog and the previous rulings`() {
        catalogSync.sync()
        sync.sync()
        scryfall.failDownload = true

        assertThatThrownBy { sync.sync(force = true) }.isInstanceOf(ScryfallApiException::class.java)
        assertThat(jdbc.queryForList("SELECT status FROM sync_runs WHERE kind = 'rulings' ORDER BY id", String::class.java))
            .containsExactly("SUCCESS", "FAILED")
        assertThat(jdbc.queryForObject("SELECT count(*) FROM card_rulings", Int::class.java)).isEqualTo(4)
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cached_cards", Int::class.java)).isEqualTo(5)
    }

    private fun ruling(name: String, position: Int, publishedAt: String, comment: String) =
        mapOf("name" to name, "position" to position, "published_at" to publishedAt, "comment" to comment)

    /** Serves the sample Oracle Cards and Rulings files instead of calling Scryfall. */
    class FakeScryfallClient :
        ScryfallClient(RestClient.builder(), ScryfallProperties("http://scryfall.invalid", "test", "application/json")) {
        var rulingsUpdatedAt: OffsetDateTime = UPDATED_AT
        var rulings: (String) -> String = { it }
        var failDownload = false
        var downloads = 0

        fun reset() {
            rulingsUpdatedAt = UPDATED_AT
            rulings = { it }
            failDownload = false
            downloads = 0
        }

        override fun getBulkDataEntry(type: String) = BulkDataEntry(
            type, "https://data.scryfall.invalid/$type.jsonl.gz", if (type == ScryfallClient.RULINGS) rulingsUpdatedAt else UPDATED_AT, 1,
        )

        override fun <T> downloadBulkFile(downloadUri: String, reader: (InputStream) -> T): T {
            if (ScryfallClient.RULINGS !in downloadUri) {
                return javaClass.getResourceAsStream("/scryfall/oracle-cards-sample.jsonl")!!.use(reader)
            }
            if (failDownload) throw ScryfallApiException("GET $downloadUri download failed with 503")
            downloads++
            val text = javaClass.getResource("/scryfall/rulings-sample.jsonl")!!.readText()
            return rulings(text).byteInputStream().use(reader)
        }
    }

    @TestConfiguration
    class Config {
        @Bean
        @Primary
        fun fakeScryfallClient() = FakeScryfallClient()
    }

    companion object {
        val UPDATED_AT: OffsetDateTime = OffsetDateTime.of(2026, 10, 29, 9, 5, 12, 0, ZoneOffset.UTC)
    }
}
