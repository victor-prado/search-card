package com.victor.mtgcardsearch.common.api

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.test.web.servlet.assertj.MockMvcTester

/** CORS for the frontend origins in `cors.allowed-origins`: read-only, except POST on the feedback form. */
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

    @Test
    fun `allows a JSON POST to the feedback form from a configured origin`() {
        assertThat(preflight("https://cards.example", "POST", "/api/feedback").header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
            .hasStatusOk()
            .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://cards.example")
            .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, "POST,OPTIONS")
            .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_HEADERS, "content-type")
            .doesNotContainHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_CREDENTIALS)
    }

    @Test
    fun `allows a POST to the usage report from a configured origin, and from no other`() {
        assertThat(preflight("https://cards.example", "POST", "/api/usage").header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "content-type"))
            .hasStatusOk()
            .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_ORIGIN, "https://cards.example")
            .hasHeader(HttpHeaders.ACCESS_CONTROL_ALLOW_METHODS, "POST,OPTIONS")
        assertThat(preflight("https://evil.example", "POST", "/api/usage")).hasStatus(HttpStatus.FORBIDDEN)
        assertThat(preflight("https://cards.example", "DELETE", "/api/usage")).hasStatus(HttpStatus.FORBIDDEN)
    }

    @Test
    fun `the feedback form takes nothing else, and no other origin`() {
        assertThat(preflight("https://evil.example", "POST", "/api/feedback")).hasStatus(HttpStatus.FORBIDDEN)
        assertThat(preflight("http://localhost:9000", "DELETE", "/api/feedback")).hasStatus(HttpStatus.FORBIDDEN)
        assertThat(preflight("http://localhost:9000", "POST", "/api/feedback").header(HttpHeaders.ACCESS_CONTROL_REQUEST_HEADERS, "authorization"))
            .hasStatus(HttpStatus.FORBIDDEN)
    }

    private fun preflight(origin: String, method: String, uri: String = "/api/cards/search") =
        mvc.options().uri(uri)
            .header(HttpHeaders.ORIGIN, origin)
            .header(HttpHeaders.ACCESS_CONTROL_REQUEST_METHOD, method)
}
