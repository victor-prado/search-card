package com.victor.mtgcardsearch.common.api

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Import
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.RestController

/** Error responses are RFC 9457 problems with a useful detail — and never leak internals. */
@SpringBootTest
@AutoConfigureMockMvc
@Import(ApiErrorTests.FailingController::class)
class ApiErrorTests(@Autowired private val mvc: MockMvcTester) {

    @Test
    fun `invalid filter values are 400 with the validation message`() {
        assertThat(mvc.get().uri("/api/cards/search?colors=X"))
            .hasStatus(HttpStatus.BAD_REQUEST)
            .hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
            .bodyJson().isLenientlyEqualTo(
                """
                {
                  "status": 400, "title": "Bad Request",
                  "detail": "Unknown color 'X'; use W, U, B, R, G or C",
                  "instance": "/api/cards/search"
                }
                """,
            )
        assertProblem("/api/cards/search?sort=power", HttpStatus.BAD_REQUEST, "Unknown sort 'power'")
        assertProblem("/api/cards/search?size=500", HttpStatus.BAD_REQUEST, "size must be between 1 and 100")
        assertProblem("/api/cards/search?cmcMin=5&cmcMax=2", HttpStatus.BAD_REQUEST, "cmcMin must not be greater than cmcMax")
        assertProblem("/api/cards/x/prices?days=0", HttpStatus.BAD_REQUEST, "days must be between 1 and 3650")
    }

    @Test
    fun `malformed or missing params are 400 problems too`() {
        assertProblem("/api/cards/search?page=abc", HttpStatus.BAD_REQUEST, null)
        assertProblem("/api/cards/search?cmcMin=lots", HttpStatus.BAD_REQUEST, null)
        assertProblem("/api/cards/autocomplete", HttpStatus.BAD_REQUEST, "Required parameter 'q' is not present.")
    }

    @Test
    fun `unknown card is a 404 problem`() {
        assertProblem("/api/cards/missing", HttpStatus.NOT_FOUND, "Card 'missing' not found")
        assertProblem("/api/cards/missing/prices", HttpStatus.NOT_FOUND, "Card 'missing' not found")
    }

    @Test
    fun `unknown route is a 404 problem`() {
        assertProblem("/api/nothing-here", HttpStatus.NOT_FOUND, null)
    }

    @Test
    fun `unexpected errors are a generic 500, without internals`() {
        assertThat(mvc.get().uri("/test/boom"))
            .hasStatus(HttpStatus.INTERNAL_SERVER_ERROR)
            .bodyJson().isLenientlyEqualTo("""{"status": 500, "detail": "Unexpected error"}""")
        assertThat(mvc.get().uri("/test/boom")).body().asString().doesNotContain("db password")
    }

    private fun assertProblem(uri: String, status: HttpStatus, detail: String?) {
        val result = mvc.get().uri(uri)
        assertThat(result).hasStatus(status).hasContentTypeCompatibleWith(MediaType.APPLICATION_PROBLEM_JSON)
        assertThat(result).bodyJson().extractingPath("$.status").isEqualTo(status.value())
        if (detail != null) assertThat(result).bodyJson().extractingPath("$.detail").asString().startsWith(detail)
    }

    @RestController
    class FailingController {
        @GetMapping("/test/boom")
        fun boom(): String = throw IllegalStateException("connection failed: db password=hunter2")
    }
}
