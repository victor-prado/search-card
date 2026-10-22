package com.victor.mtgcardsearch.sync.client

import com.fasterxml.jackson.annotation.JsonProperty
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatusCode
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.stereotype.Component
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeFormatter

/**
 * The Banco Central's PTAX service (Olinda, open data): the official dollar rate, one per business day.
 * Used only by the sync job, never by user searches (proposal 009).
 */
@Component
class PtaxClient(builder: RestClient.Builder, properties: ExchangeRateSyncProperties) {

    private val restClient = builder
        .baseUrl(properties.baseUrl)
        .requestFactory(
            SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(properties.timeout)
                setReadTimeout(properties.timeout)
            },
        )
        .defaultHeader(HttpHeaders.USER_AGENT, properties.userAgent)
        .defaultHeader(HttpHeaders.ACCEPT, "application/json")
        .defaultStatusHandler(HttpStatusCode::isError) { request, response ->
            throw PtaxApiException("${request.method} ${request.uri} failed with ${response.statusCode}")
        }
        .build()

    /**
     * The closing PTAX sell rate of each business day from [from] to [to], both included, oldest first.
     * Days without a rate (weekends, holidays, today before the closing bulletin) are simply missing.
     */
    fun dollarRates(from: LocalDate, to: LocalDate): List<DailyRate> {
        val body = restClient.get()
            .uri { uri ->
                uri.path("/CotacaoDolarPeriodo(dataInicial=@dataInicial,dataFinalCotacao=@dataFinalCotacao)")
                    .queryParam("@dataInicial", "'${DATE.format(from)}'")
                    .queryParam("@dataFinalCotacao", "'${DATE.format(to)}'")
                    .queryParam("\$format", "json")
                    .queryParam("\$select", "cotacaoVenda,dataHoraCotacao")
                    .build()
            }
            .retrieve()
            .body<PtaxResponse>()
            ?: throw PtaxApiException("CotacaoDolarPeriodo returned an empty body")
        // One bulletin per day is expected; if more come, the latest of the day wins
        return body.value
            .sortedBy { it.dateTime }
            .associateBy({ LocalDate.parse(it.dateTime.take(10)) }, { it.sellRate })
            .map { (date, rate) -> DailyRate(date, rate) }
            .sortedBy { it.date }
    }

    private companion object {
        /** OData parameters take month-day-year. */
        val DATE: DateTimeFormatter = DateTimeFormatter.ofPattern("MM-dd-yyyy")
    }
}

data class DailyRate(val date: LocalDate, val usdBrl: BigDecimal)

internal data class PtaxResponse(val value: List<PtaxQuote>)

internal data class PtaxQuote(
    @JsonProperty("cotacaoVenda") val sellRate: BigDecimal,
    /** `2026-10-22 13:12:28.123` (São Paulo time). */
    @JsonProperty("dataHoraCotacao") val dateTime: String,
)

class PtaxApiException(message: String) : RuntimeException(message)
