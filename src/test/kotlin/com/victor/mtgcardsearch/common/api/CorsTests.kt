package com.victor.mtgcardsearch.common.api

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.assertj.MockMvcTester

/** CORS for the frontend origins in `cors.allowed-origins`, read-only. */
@SpringBootTest(properties = ["cors.allowed-origins=http://localhost:9000, https://cards.example"])
@AutoConfigureMockMvc
class CorsTests(@Autowired private val mvc: MockMvcTester) {

    @Test
    fun `allows a preflight GET from a configured origin`() {
        for (origin in listOf("http://localhost:9000", "https://cards.example")) {
            assertThat(preflight(origin, "GET"))
                .hasStatusOk()
                .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, origin)
                .hasHeader(HttpHeaders.ACCESS_CONTROL_MAX_AGE, "3600")
        }
    }

    @Test
    fun `adds the allow-origin header to actual requests`() {
        assertThat(mvc.get().uri("/api/cards/autocomplete?q=bolt").header(HttpHeaders.ORIGIN, "http://localhost:9000"))
            .hasStatusOk()
            .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "http://localhost:9000")
            .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS)
    }

    @Test
    fun `rejects other origins`() {
        assertThat(preflight("https://evil.example", "GET")).hasStatus(HttpStatus.FORBIDDEN)
        assertThat(mvc.get().uri("/api/cards/autocomplete?q=bolt").header(HttpHeaders.ORIGIN, "https://evil.example"))
            .hasStatus(HttpStatus.FORBIDDEN)
    }

    @Test
    fun `rejects write methods, even from a configured origin`() {
        assertThat(preflight("http://localhost:9000", "POST")).hasStatus(HttpStatus.FORBIDDEN)
        assertThat(preflight("http://localhost:9000", "DELETE")).hasStatus(HttpStatus.FORBIDDEN)
    }

    private fun preflight(origin: String, method: String) =
        mvc.options().uri("/api/cards/search")
            .header(HttpHeaders.ORIGIN, origin)
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
}
