package com.victor.mtgcardsearch.sync.client

import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.http.client.ClientHttpResponse
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.io.InputStream
import java.net.URI
import java.time.OffsetDateTime
import java.util.zip.GZIPInputStream

/**
 * The only place the app talks to Scryfall — used by the daily sync job, never by user searches.
 * Every request carries the User-Agent and Accept headers Scryfall requires.
 */
@Component
class ScryfallClient(builder: RestClient.Builder, properties: ScryfallProperties) {

    private val restClient = builder
        .baseUrl(properties.baseUrl)
        .defaultHeader(HttpHeaders.USER_AGENT, properties.userAgent)
        .defaultHeader(HttpHeaders.ACCEPT, properties.accept)
        .defaultStatusHandler(HttpStatusCode::isError) { request, response ->
            throw ScryfallApiException("${request.method} ${request.uri}", response)
        }
        .build()

    /** All bulk files Scryfall currently offers (`GET /bulk-data`). */
    fun getBulkDataManifest(): List<BulkDataEntry> =
        restClient.get().uri("/bulk-data").retrieve().body<BulkDataList>()?.data
            ?: throw ScryfallApiException("GET /bulk-data returned an empty body")

    /** The manifest entry of one bulk file type, e.g. [ORACLE_CARDS]. */
    fun getBulkDataEntry(type: String): BulkDataEntry =
        getBulkDataManifest().find { it.type == type }
            ?: throw ScryfallApiException("Bulk data type '$type' not found in the manifest")

    /**
     * Streams a bulk file to [reader] without loading it into memory. Scryfall serves bulk files as
     * gzipped JSON Lines (`.jsonl.gz`, one card object per line); [reader] gets the decompressed stream.
     * The stream is only valid inside [reader]; the connection is closed when it returns.
     */
    fun <T> downloadBulkFile(downloadUri: String, reader: (InputStream) -> T): T =
        restClient.get().uri(URI.create(downloadUri)).exchange { request, response ->
            // exchange() skips the default status handler, so check it here
            if (response.statusCode.isError) throw ScryfallApiException("${request.method} ${request.uri}", response)
            val gzipped = response.headers.contentType?.isCompatibleWith(GZIP) == true || downloadUri.endsWith(".gz")
            val body = if (gzipped) GZIPInputStream(response.body, BUFFER_SIZE) else response.body
            body.use(reader)
        }

    /**
     * The card Scryfall finds for [name] (`GET /cards/named?fuzzy=`), or null when it finds none. Only for the few
     * names the tournament decks write differently from the catalog, like the Magic Online's "Universes Within"
     * names of Universes Beyond cards, which Scryfall keeps as the `printed_name` of a digital printing (proposta 016).
     */
    fun cardNamed(name: String): NamedCard? =
        restClient.get().uri { it.path("/cards/named").queryParam("fuzzy", name).build() }.exchange { request, response ->
            when {
                response.statusCode.value() == 404 -> null
                response.statusCode.isError -> throw ScryfallApiException("${request.method} ${request.uri}", response)
                else -> response.bodyTo(NamedCard::class.java)
            }
        }

    companion object {
        /** One entry per unique card, already collapsed to its representative printing (PRD §4). */
        const val ORACLE_CARDS = "oracle_cards"

        /** Every printing in every language (~400 MB gzipped): read only for the Portuguese translations (§4.5.1). */
        const val ALL_CARDS = "all_cards"

        /** Every printing, in English or the only language it was printed in (~80 MB gzipped): the printings of each card (§4.5.4). */
        const val DEFAULT_CARDS = "default_cards"

        /** Every Wizards and Scryfall ruling (~5 MB gzipped), linked to its card by oracle_id (§4.5.3). */
        const val RULINGS = "rulings"

        private val GZIP = MediaType("application", "gzip")
        private const val BUFFER_SIZE = 64 * 1024
    }
}

/** One item of `GET /bulk-data`. Only the fields the sync uses. */
data class BulkDataEntry(
    val type: String,
    /** Gzipped JSON Lines file (`.jsonl.gz`). */
    @JsonProperty("jsonl_download_uri") val downloadUri: String,
    @JsonProperty("updated_at") val updatedAt: OffsetDateTime,
    @JsonProperty("compressed_size") val compressedSize: Long? = null,
)

internal data class BulkDataList(val data: List<BulkDataEntry>)

/** The fields of `GET /cards/named` the tournament decks use. */
data class NamedCard(
    @JsonProperty("oracle_id") val oracleId: String?,
    val name: String,
    /** The name printed on this printing when it differs from the Oracle name; null otherwise. */
    @JsonProperty("printed_name") val printedName: String? = null,
)

class ScryfallApiException(message: String) : RuntimeException(message) {

    constructor(call: String, response: ClientHttpResponse) :
        this("$call failed with ${response.statusCode}: ${response.body.readNBytes(MAX_ERROR_BODY).decodeToString()}")

    private companion object {
        const val MAX_ERROR_BODY = 500
    }
}
