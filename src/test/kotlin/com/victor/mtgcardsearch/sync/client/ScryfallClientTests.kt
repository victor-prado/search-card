package com.victor.mtgcardsearch.sync.client

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.context.TestPropertySource
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import java.io.ByteArrayOutputStream
import java.time.OffsetDateTime
import java.time.ZoneOffset
import java.util.zip.GZIPOutputStream

@RestClientTest(ScryfallClient::class)
@EnableConfigurationProperties(ScryfallProperties::class)
@TestPropertySource(
    properties = [
        "scryfall.base-url=https://api.scryfall.test",
        "scryfall.user-agent=${ScryfallClientTests.USER_AGENT}",
        "scryfall.accept=${ScryfallClientTests.ACCEPT}",
    ],
)
class ScryfallClientTests(
    @Autowired private val client: ScryfallClient,
    @Autowired private val server: MockRestServiceServer,
) {
    @AfterEach
    fun verify() = server.verify()

    @Test
    fun `sends the required User-Agent and Accept headers and parses the manifest`() {
        server.expect(requestTo("https://api.scryfall.test/bulk-data"))
            .andExpect(method(HttpMethod.GET))
            .andExpect(header(HttpHeaders.USER_AGENT, USER_AGENT))
            .andExpect(header(HttpHeaders.ACCEPT, ACCEPT))
            .andRespond(withSuccess(MANIFEST, MediaType.APPLICATION_JSON))

        val manifest = client.getBulkDataManifest()

        assertThat(manifest.map { it.type }).containsExactly("oracle_cards", "default_cards")
        assertThat(manifest.first()).isEqualTo(
            BulkDataEntry(
                type = "oracle_cards",
                downloadUri = "https://data.scryfall.test/oracle-cards/oracle-cards-20261007090159.jsonl.gz",
                updatedAt = OffsetDateTime.of(2026, 10, 7, 9, 1, 59, 955_000_000, ZoneOffset.UTC),
                compressedSize = 24_597_497,
            ),
        )
    }

    @Test
    fun `finds the Oracle Cards entry`() {
        server.expect(requestTo("https://api.scryfall.test/bulk-data"))
            .andRespond(withSuccess(MANIFEST, MediaType.APPLICATION_JSON))

        assertThat(client.getBulkDataEntry(ScryfallClient.ORACLE_CARDS).downloadUri)
            .endsWith("oracle-cards-20261007090159.jsonl.gz")
    }

    @Test
    fun `fails clearly when the bulk type is missing`() {
        server.expect(requestTo("https://api.scryfall.test/bulk-data"))
            .andRespond(withSuccess("""{"object":"list","data":[]}""", MediaType.APPLICATION_JSON))

        assertThatThrownBy { client.getBulkDataEntry(ScryfallClient.ORACLE_CARDS) }
            .isInstanceOf(ScryfallApiException::class.java)
            .hasMessageContaining("oracle_cards")
    }

    @Test
    fun `turns an HTTP error into ScryfallApiException with Scryfall's details`() {
        server.expect(requestTo("https://api.scryfall.test/bulk-data"))
            .andRespond(
                withStatus(HttpStatus.TOO_MANY_REQUESTS)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body("""{"object":"error","status":429,"details":"Too many requests"}"""),
            )

        assertThatThrownBy { client.getBulkDataManifest() }
            .isInstanceOf(ScryfallApiException::class.java)
            .hasMessageContaining("429")
            .hasMessageContaining("Too many requests")
    }

    @Test
    fun `streams the gzipped JSON Lines file decompressed, with the required headers`() {
        val uri = "https://data.scryfall.test/oracle-cards/oracle-cards-20261007090159.jsonl.gz"
        server.expect(requestTo(uri))
            .andExpect(header(HttpHeaders.USER_AGENT, USER_AGENT))
            .andExpect(header(HttpHeaders.ACCEPT, ACCEPT))
            .andRespond(withSuccess(gzip(JSONL), MediaType("application", "gzip")))

        val lines = client.downloadBulkFile(uri) { it.bufferedReader().readLines() }

        assertThat(lines).containsExactly(*JSONL.lines().toTypedArray())
    }

    @Test
    fun `passes an uncompressed file through as is`() {
        val uri = "https://data.scryfall.test/oracle-cards/oracle-cards.jsonl"
        server.expect(requestTo(uri)).andRespond(withSuccess(JSONL, MediaType.APPLICATION_JSON))

        assertThat(client.downloadBulkFile(uri) { it.readAllBytes().decodeToString() }).isEqualTo(JSONL)
    }

    @Test
    fun `turns a download error into ScryfallApiException`() {
        val uri = "https://data.scryfall.test/oracle-cards/missing.json"
        server.expect(requestTo(uri)).andRespond(withStatus(HttpStatus.NOT_FOUND))

        assertThatThrownBy { client.downloadBulkFile(uri) { it.readAllBytes() } }
            .isInstanceOf(ScryfallApiException::class.java)
            .hasMessageContaining("404")
    }

    @Test
    fun `finds a card by a name the catalog writes another way`() {
        server.expect(requestTo("https://api.scryfall.test/cards/named?fuzzy=Darval,%20Whose%20Web%20Protects"))
            .andExpect(header(HttpHeaders.USER_AGENT, USER_AGENT))
            .andRespond(
                withSuccess(
                    """{"object":"card","oracle_id":"505231d8","name":"Spider-Man, Web-Slinger","printed_name":"Darval, Whose Web Protects","set":"om1"}""",
                    MediaType.APPLICATION_JSON,
                ),
            )

        assertThat(client.cardNamed("Darval, Whose Web Protects"))
            .isEqualTo(NamedCard("505231d8", "Spider-Man, Web-Slinger", "Darval, Whose Web Protects"))
    }

    @Test
    fun `a name Scryfall does not find is no card, not an error`() {
        server.expect(requestTo("https://api.scryfall.test/cards/named?fuzzy=Not%20a%20Card"))
            .andRespond(withStatus(HttpStatus.NOT_FOUND).contentType(MediaType.APPLICATION_JSON).body("""{"object":"error","status":404}"""))

        assertThat(client.cardNamed("Not a Card")).isNull()
    }

    companion object {
        const val USER_AGENT = "mtg-card-search/test"
        const val ACCEPT = "application/json;q=0.9,*/*;q=0.8"

        val JSONL = """
            {"object":"card","name":"Black Lotus"}
            {"object":"card","name":"Lightning Bolt"}
        """.trimIndent()

        fun gzip(text: String): ByteArray =
            ByteArrayOutputStream().also { out -> GZIPOutputStream(out).use { it.write(text.toByteArray()) } }.toByteArray()

        // Copy of a real GET /bulk-data response (2026-10-07), descriptions trimmed
        val MANIFEST = """
            {
              "object": "list",
              "has_more": false,
              "data": [
                {
                  "object": "bulk_data",
                  "id": "27bf3214-1271-490b-bdfe-c0be6c23d02e",
                  "type": "oracle_cards",
                  "updated_at": "2026-10-07T09:01:59.955+00:00",
                  "uri": "https://api.scryfall.test/bulk-data/27bf3214-1271-490b-bdfe-c0be6c23d02e",
                  "name": "Oracle Cards",
                  "description": "A JSON file containing one Scryfall card object for each Oracle ID on Scryfall.",
                  "jsonl_download_uri": "https://data.scryfall.test/oracle-cards/oracle-cards-20261007090159.jsonl.gz",
                  "compressed_size": 24597497
                },
                {
                  "object": "bulk_data",
                  "type": "default_cards",
                  "updated_at": "2026-10-07T09:10:00.000+00:00",
                  "jsonl_download_uri": "https://data.scryfall.test/default-cards/default-cards-20261007091000.jsonl.gz",
                  "compressed_size": 120000000
                }
              ]
            }
        """.trimIndent()
    }
}
