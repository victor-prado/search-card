package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.BulkDataEntry
import com.victor.mtgcardsearch.sync.client.ScryfallApiException
import com.victor.mtgcardsearch.sync.client.ScryfallClient
import com.victor.mtgcardsearch.sync.client.ScryfallProperties
import org.assertj.core.api.Assertions.assertThat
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
 * Syncs the sample catalog, then the printings from a sample Default Cards file (real lines, trimmed: printings
 * of catalog cards, an online-only one, a token, an art series card and a card outside the catalog). Each test
 * rolls back; a failed sync, which needs its own transaction to roll back, is in [PrintingsSyncFailureTests].
 */
@SpringBootTest
@Transactional
class PrintingsSyncServiceTests(
    @Autowired private val catalogSync: ScryfallSyncService,
    @Autowired private val sync: PrintingsSyncService,
    @Autowired private val scryfall: FakeScryfallClient,
    @Autowired private val jdbc: JdbcTemplate,
) {
    @BeforeEach
    fun resetFake() = scryfall.reset()

    @Test
    fun `keeps the paper printings of catalog cards`() {
        catalogSync.sync()

        val result = sync.sync() as PrintingsSyncResult.Completed

        assertThat(result.printings).isEqualTo(7)
        assertThat(result.cards).isEqualTo(4)
        assertThat(result.read).isEqualTo(11)
        assertThat(
            jdbc.queryForList(
                """
                SELECT c.name, p.set_code, p.collector_number, p.price_usd::text AS price FROM card_printings p
                JOIN cached_cards c ON c.oracle_id = p.oracle_id ORDER BY c.name, p.released_at DESC
                """.trimIndent(),
            ).map { listOf(it["name"], it["set_code"], it["collector_number"], it["price"]) },
        ).containsExactly(
            listOf("Black Lotus", "lea", "232", null),
            listOf("Bonecrusher Giant // Stomp", "eld", "115", "0.33"),
            listOf("Delver of Secrets // Insectile Aberration", "dbl", "47", "1.15"),
            listOf("Delver of Secrets // Insectile Aberration", "mid", "47", "0.28"),
            listOf("Delver of Secrets // Insectile Aberration", "isd", "51", "0.33"),
            listOf("Fire // Ice", "mh2", "290", "0.24"),
            listOf("Fire // Ice", "apc", "128", "3.35"),
        )
        assertThat(jdbc.queryForList("SELECT status, cards_upserted, cards_skipped FROM sync_runs WHERE kind = 'printings'"))
            .singleElement().isEqualTo(mapOf("status" to "SUCCESS", "cards_upserted" to 7, "cards_skipped" to 4))
    }

    @Test
    fun `stores the image of each face of a transforming card`() {
        catalogSync.sync()
        sync.sync()

        val faces = jdbc.queryForObject(
            "SELECT jsonb_path_query_array(faces, '$[*].faceIndex')::text FROM card_printings WHERE set_code = 'isd'",
            String::class.java,
        )
        assertThat(faces).isEqualTo("[0, 1]")
        assertThat(jdbc.queryForObject("SELECT count(*) FROM card_printings WHERE faces IS NULL", Int::class.java)).isEqualTo(4)
    }

    @Test
    fun `replaces the whole table on the next sync`() {
        catalogSync.sync()
        sync.sync()
        scryfall.printings = { it.lines().filter { line -> "\"set\":\"apc\"" in line.replace(" ", "") }.joinToString("\n") }

        val result = sync.sync(force = true) as PrintingsSyncResult.Completed

        assertThat(result.printings).isEqualTo(1)
        assertThat(jdbc.queryForList("SELECT set_code FROM card_printings", String::class.java)).containsExactly("apc")
    }

    @Test
    fun `skips the download while the file is unchanged, unless forced`() {
        catalogSync.sync()
        sync.sync()
        scryfall.downloads = 0

        assertThat(sync.sync()).isEqualTo(PrintingsSyncResult.Unchanged)
        assertThat(scryfall.downloads).isZero()

        assertThat(sync.sync(force = true)).isInstanceOf(PrintingsSyncResult.Completed::class.java)
        scryfall.printingsUpdatedAt = UPDATED_AT.plusDays(1)
        assertThat(sync.sync()).isInstanceOf(PrintingsSyncResult.Completed::class.java)
        assertThat(scryfall.downloads).isEqualTo(2)
        assertThat(jdbc.queryForObject("SELECT count(*) FROM card_printings", Int::class.java)).isEqualTo(7)
    }

    @Test
    fun `waits for the catalog`() {
        assertThat(sync.sync()).isEqualTo(PrintingsSyncResult.EmptyCatalog)
        assertThat(scryfall.downloads).isZero()
    }

    @Test
    fun `follows the card when its representative printing changes`() {
        catalogSync.sync()
        sync.sync()

        jdbc.update("UPDATE cached_cards SET oracle_id = 'renamed' WHERE name = 'Fire // Ice'")

        assertThat(jdbc.queryForObject("SELECT count(*) FROM card_printings WHERE oracle_id = 'renamed'", Int::class.java)).isEqualTo(2)
    }

    /** Serves the sample Oracle Cards and Default Cards files instead of calling Scryfall. */
    class FakeScryfallClient :
        ScryfallClient(RestClient.builder(), ScryfallProperties("http://scryfall.invalid", "test", "application/json")) {
        var printingsUpdatedAt: OffsetDateTime = UPDATED_AT
        var printings: (String) -> String = { it }
        var failMidway = false
        var downloads = 0

        fun reset() {
            printingsUpdatedAt = UPDATED_AT
            printings = { it }
            failMidway = false
            downloads = 0
        }

        override fun getBulkDataEntry(type: String) = BulkDataEntry(
            type, "https://data.scryfall.invalid/$type.jsonl.gz", if (type == ScryfallClient.DEFAULT_CARDS) printingsUpdatedAt else UPDATED_AT, 1,
        )

        override fun <T> downloadBulkFile(downloadUri: String, reader: (InputStream) -> T): T {
            if (ScryfallClient.DEFAULT_CARDS !in downloadUri) {
                return javaClass.getResourceAsStream("/scryfall/oracle-cards-sample.jsonl")!!.use(reader)
            }
            downloads++
            val text = printings(javaClass.getResource("/scryfall/default-cards-sample.jsonl")!!.readText())
            // A connection that drops after a few lines: the rows already written in this sync must not stay
            val input = if (failMidway) FailingInput(text.lines().take(5).joinToString("\n", postfix = "\n")) else text.byteInputStream()
            return input.use(reader)
        }
    }

    private class FailingInput(text: String) : InputStream() {
        private val bytes = text.byteInputStream()

        override fun read(): Int = bytes.read().takeIf { it >= 0 } ?: throw ScryfallApiException("download failed midway")
    }

    @TestConfiguration
    class Config {
        @Bean
        @Primary
        fun fakeScryfallClient() = FakeScryfallClient()
    }

    companion object {
        val UPDATED_AT: OffsetDateTime = OffsetDateTime.of(2026, 11, 30, 10, 6, 28, 0, ZoneOffset.UTC)
    }
}
