package com.victor.mtgcardsearch.sync.client

import com.victor.mtgcardsearch.sync.service.TopDeckEventRecord
import org.springframework.http.HttpHeaders
import org.springframework.http.MediaType
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.Instant

/**
 * The tournaments API of TopDeck.gg (proposta 017): `POST /v2/tournaments` searches the completed events of a
 * format and returns each with its standings and decklists. Free, with a key and a visible credit where the data
 * is shown. Used only by the sync job, never by user requests.
 */
@Component
class TopDeckClient(builder: RestClient.Builder, private val properties: TopDeckProperties, private val mapper: JsonMapper) {

    private val restClient = builder
        .baseUrl(properties.baseUrl)
        .requestFactory(
            SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(properties.timeout)
                setReadTimeout(properties.timeout)
            },
        )
        .defaultHeader(HttpHeaders.USER_AGENT, properties.userAgent)
        .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
        .defaultHeader(HttpHeaders.AUTHORIZATION, properties.apiKey)
        .build()

    /**
     * The completed events of the format with at least `minPlayers` players that started from [start] to [end], read
     * one at a time from the response (a week of EDH is about 15 MB of JSON), each kept only as what the site shows.
     */
    fun events(start: Instant, end: Instant): List<TopDeckEventRecord> {
        val body = mapOf(
            "game" to GAME,
            "format" to properties.format,
            "start" to start.epochSecond,
            "end" to end.epochSecond,
            "participantMin" to properties.minPlayers,
            "columns" to listOf("decklist", "wins", "draws", "losses"),
        )
        return restClient.post().uri("/v2/tournaments")
            .contentType(MediaType.APPLICATION_JSON)
            .body(body)
            .exchange { request, response ->
                if (response.statusCode.isError) {
                    throw TopDeckApiException("${request.method} ${request.uri} failed with ${response.statusCode}")
                }
                response.body.use { input ->
                    mapper.readerFor(JsonNode::class.java).readValues<JsonNode>(input).use { events ->
                        events.asSequence().mapNotNull(TopDeckEventRecord::from).toList()
                    }
                }
            }
    }

    companion object {
        const val GAME = "Magic: The Gathering"
    }
}

class TopDeckApiException(message: String) : RuntimeException(message)
