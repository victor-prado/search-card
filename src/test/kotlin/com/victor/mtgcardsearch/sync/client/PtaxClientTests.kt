package com.victor.mtgcardsearch.sync.client

import com.sun.net.httpserver.HttpExchange
import com.sun.net.httpserver.HttpServer
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.web.client.ResourceAccessException
import org.springframework.web.client.RestClient
import java.net.InetSocketAddress
import java.net.URLDecoder
import java.time.Duration
import java.time.LocalDate

/**
 * Against a local HTTP server rather than MockRestServiceServer: the client sets its own request factory
 * (for the timeouts), which a mock bound to the builder would not survive.
 */
class PtaxClientTests {
    private val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0).apply { start() }
    private val requests = mutableListOf<HttpExchange>()
    private val queries = mutableListOf<String>()

    @AfterEach
    fun stop() = server.stop(0)

    private fun respond(status: Int = 200, delay: Duration = Duration.ZERO, body: String = "") {
        server.createContext("/") { exchange ->
            requests += exchange
            queries += URLDecoder.decode(exchange.requestURI.rawPath + "?" + exchange.requestURI.rawQuery, Charsets.UTF_8)
            Thread.sleep(delay.toMillis())
            val bytes = body.toByteArray()
            exchange.responseHeaders.add("Content-Type", "application/json")
            exchange.sendResponseHeaders(status, bytes.size.toLong().takeIf { it > 0 } ?: -1)
            exchange.responseBody.use { it.write(bytes) }
        }
    }

    private fun client(timeout: Duration = Duration.ofSeconds(5)) = PtaxClient(
        RestClient.builder(),
        ExchangeRateSyncProperties(baseUrl = "http://127.0.0.1:${server.address.port}/odata", userAgent = USER_AGENT, timeout = timeout),
    )

    @Test
    fun `asks for the period in month-day-year with the User-Agent and parses the sell rates`() {
        respond(body = RESPONSE)

        val rates = client().dollarRates(LocalDate.of(2026, 10, 16), LocalDate.of(2026, 10, 22))

        assertThat(queries.single()).isEqualTo(
            "/odata/CotacaoDolarPeriodo(dataInicial=@dataInicial,dataFinalCotacao=@dataFinalCotacao)" +
                "?@dataInicial='10-16-2026'&@dataFinalCotacao='10-22-2026'&\$format=json&\$select=cotacaoVenda,dataHoraCotacao",
        )
        assertThat(requests.single().requestHeaders.getFirst("User-Agent")).isEqualTo(USER_AGENT)
        assertThat(requests.single().requestHeaders.getFirst("Accept")).isEqualTo("application/json")
        assertThat(rates).containsExactly(
            DailyRate(LocalDate.of(2026, 10, 16), "5.0826".toBigDecimal()),
            DailyRate(LocalDate.of(2026, 10, 21), "5.0277".toBigDecimal()),
            DailyRate(LocalDate.of(2026, 10, 22), "5.0383".toBigDecimal()),
        )
    }

    @Test
    fun `returns nothing for a period without business days`() {
        respond(body = """{"@odata.context":"x","value":[]}""")

        assertThat(client().dollarRates(LocalDate.of(2026, 10, 17), LocalDate.of(2026, 10, 18))).isEmpty()
    }

    @Test
    fun `fails on an error status`() {
        respond(status = 503)

        assertThatThrownBy { client().dollarRates(LocalDate.of(2026, 10, 22), LocalDate.of(2026, 10, 22)) }
            .isInstanceOf(PtaxApiException::class.java)
            .hasMessageContaining("503")
    }

    @Test
    fun `gives up on a server that does not answer`() {
        respond(delay = Duration.ofSeconds(3), body = RESPONSE)

        assertThatThrownBy { client(timeout = Duration.ofMillis(300)).dollarRates(LocalDate.of(2026, 10, 22), LocalDate.of(2026, 10, 22)) }
            .isInstanceOf(ResourceAccessException::class.java)
    }

    private companion object {
        const val USER_AGENT = "mtg-card-search/test"

        // Shape of the Olinda response; out of order and with a second bulletin on the 21st, to check sorting
        val RESPONSE = """
            {"@odata.context":"https://olinda.bcb.gov.br/olinda/servico/PTAX/versao/v1/odata${'$'}metadata#_CotacaoDolarPeriodo(cotacaoVenda,dataHoraCotacao)",
             "value":[
              {"cotacaoVenda":5.0383,"dataHoraCotacao":"2026-10-22 13:12:28.123"},
              {"cotacaoVenda":5.0826,"dataHoraCotacao":"2026-10-16 13:04:11.5"},
              {"cotacaoVenda":5.0101,"dataHoraCotacao":"2026-10-21 10:06:02.7"},
              {"cotacaoVenda":5.0277,"dataHoraCotacao":"2026-10-21 13:09:55.84"}
             ]}
        """.trimIndent()
    }
}
