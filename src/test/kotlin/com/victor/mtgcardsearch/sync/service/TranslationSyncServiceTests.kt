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
 * Syncs the sample catalog, then the translations from a sample All Cards file (real lines: an English one,
 * Portuguese printings of the catalog cards and one of a card outside it). Each test rolls back.
 */
@SpringBootTest
@Transactional
class TranslationSyncServiceTests(
    @Autowired private val catalogSync: ScryfallSyncService,
    @Autowired private val sync: TranslationSyncService,
    @Autowired private val scryfall: FakeScryfallClient,
    @Autowired private val jdbc: JdbcTemplate,
) {
    @BeforeEach
    fun resetFake() = scryfall.reset()

    @Test
    fun `keeps the key of every Portuguese printing of each card, also the ones not chosen`() {
        catalogSync.sync()
        sync.sync()

        assertThat(
            jdbc.queryForList(
                """
                SELECT c.name, array_to_string(t.printings, ',') AS printings FROM card_translations t
                JOIN cached_cards c ON c.oracle_id = t.oracle_id ORDER BY c.name
                """.trimIndent(),
            ).map { it["name"] to it["printings"] },
        ).containsExactly(
            "Bonecrusher Giant // Stomp" to "clb:781,eld:115",
            "Delver of Secrets // Insectile Aberration" to "isd:51,mid:47",
            "Fire // Ice" to "apc:128",
        )
    }

    @Test
    fun `keeps the best Portuguese printing of each catalog card`() {
        catalogSync.sync()

        val result = sync.sync() as TranslationSyncResult.Completed

        assertThat(result.translations).isEqualTo(3)
        assertThat(result.printings).isEqualTo(6) // Lightning Bolt is not in the sample catalog
        assertThat(
            jdbc.queryForList(
                """
                SELECT c.name, t.lang, t.printed_name, t.set_code FROM card_translations t
                JOIN cached_cards c ON c.oracle_id = t.oracle_id ORDER BY c.name
                """.trimIndent(),
            ),
        ).containsExactly(
            mapOf("name" to "Bonecrusher Giant // Stomp", "lang" to "pt", "printed_name" to "Gigante Esmaga-ossos // Pisar", "set_code" to "clb"),
            mapOf("name" to "Delver of Secrets // Insectile Aberration", "lang" to "pt", "printed_name" to "Investigador de Segredos // Aberração Insetídea", "set_code" to "isd"),
            mapOf("name" to "Fire // Ice", "lang" to "pt", "printed_name" to "Fogo // Gelo", "set_code" to "apc"),
        )
        assertThat(jdbc.queryForList("SELECT kind, status, cards_upserted, cards_skipped FROM sync_runs WHERE kind = 'translations_pt'"))
            .singleElement().isEqualTo(mapOf("kind" to "translations_pt", "status" to "SUCCESS", "cards_upserted" to 3, "cards_skipped" to 3))
    }

    @Test
    fun `stores the faces as JSON and drops placeholder images`() {
        catalogSync.sync()
        sync.sync()

        val delverFaces = jdbc.queryForList(
            """
            SELECT f->>'faceIndex' AS i, f->>'printedName' AS name, f->>'printedText' AS text, f->>'imageUrl' IS NOT NULL AS image
            FROM card_translations t JOIN cached_cards c ON c.oracle_id = t.oracle_id, jsonb_array_elements(t.faces) f
            WHERE c.name LIKE 'Delver%' ORDER BY 1
            """.trimIndent(),
        )
        assertThat(delverFaces.map { it["name"] }).containsExactly("Investigador de Segredos", "Aberração Insetídea")
        assertThat(delverFaces.map { it["text"] }.last()).isEqualTo("Voar")
        assertThat(delverFaces.map { it["image"] }).containsOnly(true)

        assertThat(jdbc.queryForObject("SELECT image_url FROM card_translations WHERE printed_name = 'Fogo // Gelo'", String::class.java))
            .isNull()
    }

    @Test
    fun `matches names without accents`() {
        catalogSync.sync()
        sync.sync()

        assertThat(
            jdbc.queryForList(
                "SELECT printed_name FROM card_translations WHERE f_unaccent(lower(printed_name)) LIKE ?",
                String::class.java,
                "%aberracao insetidea%",
            ),
        ).containsExactly("Investigador de Segredos // Aberração Insetídea")
    }

    @Test
    fun `skips the download until the last sync is older than max-age, unless forced`() {
        catalogSync.sync()
        sync.sync()
        scryfall.downloads = 0

        assertThat(sync.sync()).isEqualTo(TranslationSyncResult.Fresh)
        assertThat(scryfall.downloads).isZero()

        val forced = sync.sync(force = true) as TranslationSyncResult.Completed
        assertThat(forced.translations).isEqualTo(3)
        assertThat(jdbc.queryForObject("SELECT count(*) FROM card_translations", Int::class.java)).isEqualTo(3)
    }

    @Test
    fun `runs again once the last sync is older than max-age`() {
        catalogSync.sync()
        sync.sync()
        jdbc.update("UPDATE sync_runs SET finished_at = finished_at - interval '8 days' WHERE kind = 'translations_pt'")

        assertThat(sync.sync()).isInstanceOf(TranslationSyncResult.Completed::class.java)
    }

    @Test
    fun `keeps the catalog skip check apart from the translations`() {
        catalogSync.sync()
        scryfall.updatedAt = UPDATED_AT.plusDays(3) // All Cards is newer than the Oracle Cards file synced
        sync.sync()
        scryfall.updatedAt = UPDATED_AT

        assertThat(catalogSync.sync()).isEqualTo(SyncResult.Unchanged)
    }

    @Test
    fun `waits for the catalog`() {
        assertThat(sync.sync()).isEqualTo(TranslationSyncResult.EmptyCatalog)
        assertThat(scryfall.downloads).isZero()
    }

    @Test
    fun `records a failed run, keeping the catalog and the previous translations`() {
        catalogSync.sync()
        sync.sync()
        scryfall.failDownload = true

        assertThatThrownBy { sync.sync(force = true) }.isInstanceOf(ScryfallApiException::class.java)
        assertThat(jdbc.queryForList("SELECT status FROM sync_runs WHERE kind = 'translations_pt' ORDER BY id", String::class.java))
            .containsExactly("SUCCESS", "FAILED")
        assertThat(jdbc.queryForObject("SELECT count(*) FROM card_translations", Int::class.java)).isEqualTo(3)
        assertThat(jdbc.queryForObject("SELECT count(*) FROM cached_cards", Int::class.java)).isEqualTo(5)
    }

    /** Serves the sample Oracle Cards and All Cards files instead of calling Scryfall. */
    class FakeScryfallClient :
        ScryfallClient(RestClient.builder(), ScryfallProperties("http://scryfall.invalid", "test", "application/json")) {
        var updatedAt: OffsetDateTime = UPDATED_AT
        var failDownload = false
        var downloads = 0

        fun reset() {
            updatedAt = UPDATED_AT
            failDownload = false
            downloads = 0
        }

        override fun getBulkDataEntry(type: String) =
            BulkDataEntry(type, "https://data.scryfall.invalid/$type.jsonl.gz", updatedAt, 1)

        override fun <T> downloadBulkFile(downloadUri: String, reader: (InputStream) -> T): T {
            val file = when {
                ScryfallClient.ALL_CARDS in downloadUri -> "all-cards-sample.jsonl"
                else -> "oracle-cards-sample.jsonl"
            }
            if (failDownload && file.startsWith("all-cards")) throw ScryfallApiException("GET $downloadUri download failed with 503")
            if (file.startsWith("all-cards")) downloads++
            return javaClass.getResourceAsStream("/scryfall/$file")!!.use(reader)
        }
    }

    @TestConfiguration
    class Config {
        @Bean
        @Primary
        fun fakeScryfallClient() = FakeScryfallClient()
    }

    companion object {
        val UPDATED_AT: OffsetDateTime = OffsetDateTime.of(2026, 10, 15, 9, 18, 36, 0, ZoneOffset.UTC)
    }
}
