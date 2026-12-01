package com.victor.mtgcardsearch.sync.client

import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import tools.jackson.databind.DeserializationFeature
import tools.jackson.databind.JsonNode
import tools.jackson.databind.json.JsonMapper
import java.time.YearMonth

/**
 * The decklists the Magic Online publishes on www.mtgo.com (proposta 016). There is no API: the monthly index
 * links to one page per event, and each page carries the event as JSON in a script
 * (`window.MTGO.decklists.data = {…};`). Used only by the sync job, never by user requests.
 */
@Component
class MtgoClient(builder: RestClient.Builder, properties: MtgoDecklistsProperties, private val mapper: JsonMapper) {

    private val restClient = builder
        .baseUrl(properties.baseUrl)
        .requestFactory(
            SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(properties.timeout)
                setReadTimeout(properties.timeout)
            },
        )
        .defaultHeader(HttpHeaders.USER_AGENT, properties.userAgent)
        .defaultHeader(HttpHeaders.ACCEPT, "text/html")
        .defaultStatusHandler(HttpStatusCode::isError) { request, response ->
            throw MtgoApiException("${request.method} ${request.uri} failed with ${response.statusCode}")
        }
        .build()

    /** The page name of every event published in [month], as linked from `/decklists/YYYY/MM`, without repeats. */
    fun eventsOf(month: YearMonth): List<String> {
        val html = get("/decklists/%d/%02d".format(month.year, month.monthValue))
        return eventLinks(html)
    }

    /**
     * The event JSON of `/decklist/{pageName}`. The site sends an event it does not have (yet) to the decklist
     * index, which has no event data: that is a [MtgoEventMissingException], not a failure to ask again at once.
     */
    fun event(pageName: String): JsonNode = eventData(get("/decklist/$pageName"), mapper)
        ?: throw MtgoEventMissingException("GET /decklist/$pageName has no decklist data")

    private fun get(path: String): String =
        restClient.get().uri(path).retrieve().body<String>() ?: throw MtgoApiException("GET $path returned an empty body")

    companion object {
        private val EVENT_LINK = Regex("""href="/decklist/([a-z0-9-]+)"""")
        private val DATA = Regex("""window\.MTGO\.decklists\.data\s*=\s*""")

        fun eventLinks(html: String): List<String> = EVENT_LINK.findAll(html).map { it.groupValues[1] }.distinct().toList()

        /** The JSON object that follows `window.MTGO.decklists.data =` in an event page, or null without it. */
        fun eventData(html: String, mapper: JsonMapper): JsonNode? {
            val start = DATA.find(html)?.range?.last?.plus(1) ?: return null
            // Reads only the first value: the `;` and the script that follow it are not JSON
            return mapper.readerFor(JsonNode::class.java)
                .without(DeserializationFeature.FAIL_ON_TRAILING_TOKENS)
                .readValue(html.substring(start))
        }
    }
}

open class MtgoApiException(message: String) : RuntimeException(message)

class MtgoEventMissingException(message: String) : MtgoApiException(message)
