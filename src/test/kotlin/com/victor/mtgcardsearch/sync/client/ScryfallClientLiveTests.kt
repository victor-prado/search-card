package com.victor.mtgcardsearch.sync.client

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.restclient.test.autoconfigure.AutoConfigureMockRestServiceServer
import org.springframework.boot.context.properties.EnableConfigurationProperties
import org.springframework.boot.restclient.test.autoconfigure.RestClientTest

/**
 * Hits the real Scryfall API — off by default. Run with:
 *   SCRYFALL_LIVE_TEST=true ./gradlew test --tests '*ScryfallClientLiveTests'
 */
@RestClientTest(ScryfallClient::class)
@EnableConfigurationProperties(ScryfallProperties::class)
@AutoConfigureMockRestServiceServer(enabled = false)
@EnabledIfEnvironmentVariable(named = "SCRYFALL_LIVE_TEST", matches = "true")
class ScryfallClientLiveTests(@Autowired private val client: ScryfallClient) {

    @Test
    fun `reads the manifest and the first card of the Oracle Cards file`() {
        val entry = client.getBulkDataEntry(ScryfallClient.ORACLE_CARDS)
        assertThat(entry.downloadUri).startsWith("https://")

        // Only the first line — the reader returns early and the connection is closed
        val firstLine = client.downloadBulkFile(entry.downloadUri) { it.bufferedReader().readLine() }

        assertThat(firstLine).startsWith("{").contains("\"object\":\"card\"").contains("\"oracle_id\"")
    }
}
