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
 * Runs the whole sync against the real Postgres, with a fake Scryfall serving the sample bulk file.
 * Each test rolls back. Needs the local database up.
 */
@SpringBootTest
@Transactional
class ScryfallSyncServiceTests(
    @Autowired private val sync: ScryfallSyncService,
    @Autowired private val scryfall: FakeScryfallClient,
    @Autowired private val jdbc: JdbcTemplate,
) {
    @BeforeEach
    fun resetFake() = scryfall.reset()

    @Test
    fun `loads the cards, their faces and today's prices, skipping extras`() {
        val result = sync.sync() as SyncResult.Completed

        assertThat(result.cardsUpserted).isEqualTo(5)
        assertThat(result.cardsSkipped).isEqualTo(2)
        assertThat(result.pricesCaptured).isEqualTo(4) // Black Lotus has no USD price
        assertThat(names("SELECT name FROM cached_cards ORDER BY name")).containsExactly(
            "Black Lotus", "Bonecrusher Giant // Stomp", "Delver of Secrets // Insectile Aberration", "Fire // Ice", "Gleemax",
        )
        assertThat(count("card_faces")).isEqualTo(6)
        assertThat(jdbc.queryForObject("SELECT cmc FROM cached_cards WHERE name = 'Gleemax'", String::class.java))
            .isEqualTo("1000000.00")
        assertThat(jdbc.queryForObject("SELECT DISTINCT captured_at::text FROM price_history", String::class.java))
            .isEqualTo("2026-10-07")
        assertThat(jdbc.queryForObject("SELECT DISTINCT updated_at FROM cached_cards", OffsetDateTime::class.java)!!.toInstant())
            .isEqualTo(UPDATED_AT.toInstant())
        assertThat(jdbc.queryForList("SELECT status, cards_upserted, cards_skipped FROM sync_runs"))
            .singleElement().isEqualTo(mapOf("status" to "SUCCESS", "cards_upserted" to 5, "cards_skipped" to 2))
    }

    @Test
    fun `stores multi-face text and colors where search can find them`() {
        sync.sync()

        assertThat(names("SELECT name FROM cached_cards WHERE oracle_text ILIKE '%flying%'"))
            .contains("Delver of Secrets // Insectile Aberration")
        assertThat(names("""SELECT name FROM cached_cards WHERE colors @> '["U"]'"""))
            .containsExactlyInAnyOrder("Delver of Secrets // Insectile Aberration", "Fire // Ice")
    }

    @Test
    fun `stores power, toughness and the color indicator of each face`() {
        sync.sync()

        assertThat(
            jdbc.queryForList(
                """
                SELECT f.power || '/' || f.toughness AS pt, f.color_indicator::text AS indicator
                FROM card_faces f JOIN cached_cards c ON c.id = f.card_id
                WHERE c.name LIKE 'Delver%' ORDER BY f.face_index
                """.trimIndent(),
            ),
        ).containsExactly(mapOf("pt" to "1/1", "indicator" to null), mapOf("pt" to "3/2", "indicator" to "[\"U\"]"))
        assertThat(jdbc.queryForObject("SELECT power || '/' || toughness FROM cached_cards WHERE name LIKE 'Bonecrusher%'", String::class.java))
            .isEqualTo("4/3")
    }

    @Test
    fun `skips the download when the bulk file has not changed`() {
        sync.sync()
        scryfall.downloads = 0

        assertThat(sync.sync()).isEqualTo(SyncResult.Unchanged)
        assertThat(scryfall.downloads).isZero()
    }

    @Test
    fun `is idempotent when forced to run again`() {
        sync.sync()
        val result = sync.sync(force = true) as SyncResult.Completed

        assertThat(result.cardsUpserted).isEqualTo(5)
        assertThat(count("cached_cards")).isEqualTo(5)
        assertThat(count("card_faces")).isEqualTo(6)
        assertThat(count("price_history")).isEqualTo(4)
    }

    @Test
    fun `follows a new representative printing, keeping the card's price history`() {
        sync.sync()
        val delverOracleId = jdbc.queryForObject("SELECT oracle_id FROM cached_cards WHERE name LIKE 'Delver%'", String::class.java)
        scryfall.transform = { it.replace(DELVER_ID, "new-delver-printing") }
        scryfall.updatedAt = UPDATED_AT.plusDays(1)

        sync.sync()

        assertThat(jdbc.queryForObject("SELECT id FROM cached_cards WHERE oracle_id = ?", String::class.java, delverOracleId))
            .isEqualTo("new-delver-printing")
        assertThat(jdbc.queryForList("SELECT captured_at::text FROM price_history WHERE card_id = 'new-delver-printing' ORDER BY 1", String::class.java))
            .containsExactly("2026-10-07", "2026-10-08")
        assertThat(jdbc.queryForObject("SELECT count(*) FROM card_faces WHERE card_id = 'new-delver-printing'", Int::class.java))
            .isEqualTo(2)
        assertThat(count("cached_cards")).isEqualTo(5)
    }

    @Test
    fun `records a failed run and rethrows`() {
        scryfall.failDownload = true

        assertThatThrownBy { sync.sync() }.isInstanceOf(ScryfallApiException::class.java)
        assertThat(jdbc.queryForList("SELECT status, error FROM sync_runs"))
            .singleElement().satisfies({
                assertThat(it["status"]).isEqualTo("FAILED")
                assertThat(it["error"] as String).contains("download failed")
            })
    }

    private fun count(table: String) = jdbc.queryForObject("SELECT count(*) FROM $table", Int::class.java)

    private fun names(sql: String): List<String?> = jdbc.queryForList(sql, String::class.java)

    /** Serves the sample bulk file (or [bulkFiles], concatenated) instead of calling Scryfall. */
    class FakeScryfallClient :
        ScryfallClient(RestClient.builder(), ScryfallProperties("http://scryfall.invalid", "test", "application/json")) {
        var updatedAt: OffsetDateTime = UPDATED_AT
        var bulkFiles = listOf(SAMPLE)
        var transform: (String) -> String = { it }
        var failDownload = false
        var downloads = 0

        fun reset() {
            updatedAt = UPDATED_AT
            bulkFiles = listOf(SAMPLE)
            transform = { it }
            failDownload = false
            downloads = 0
        }

        override fun getBulkDataEntry(type: String) =
            BulkDataEntry(type, "https://data.scryfall.invalid/oracle-cards.jsonl.gz", updatedAt, 1)

        override fun <T> downloadBulkFile(downloadUri: String, reader: (InputStream) -> T): T {
            if (failDownload) throw ScryfallApiException("GET $downloadUri download failed with 503")
            downloads++
            val text = bulkFiles.joinToString("") { javaClass.getResource("/scryfall/$it")!!.readText() }
            return transform(text).byteInputStream().use(reader)
        }
    }

    @TestConfiguration
    class Config {
        @Bean
        @Primary
        fun fakeScryfallClient() = FakeScryfallClient()
    }

    companion object {
        const val SAMPLE = "oracle-cards-sample.jsonl"
        val UPDATED_AT: OffsetDateTime = OffsetDateTime.of(2026, 10, 7, 9, 1, 59, 0, ZoneOffset.UTC)
        private const val DELVER_ID = "6904ea20-e504-47da-95a0-08739fdde260"
    }
}
