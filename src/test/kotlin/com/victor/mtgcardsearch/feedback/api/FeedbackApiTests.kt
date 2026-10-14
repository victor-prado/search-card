package com.victor.mtgcardsearch.feedback.api

import com.victor.mtgcardsearch.feedback.domain.Feedback
import com.victor.mtgcardsearch.feedback.repository.FeedbackRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional
import java.time.Clock
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.atomic.AtomicInteger

/** POST /api/feedback end to end (MockMvc → service → test database), rolled back after each test. */
@SpringBootTest(properties = ["feedback.rate-limit.max=3", "feedback.rate-limit.window=1h"])
@AutoConfigureMockMvc
@Transactional
class FeedbackApiTests(
    @Autowired private val mvc: MockMvcTester,
    @Autowired private val repository: FeedbackRepository,
) {
    // The rate limiter lives across tests (same context): each test sends from its own IP
    private val ip = "203.0.113.${NEXT_IP.incrementAndGet()}"

    @Test
    fun `stores the feedback, trimmed, with the name waiting for approval`() {
        assertThat(post("""{"usage": "  ver se a carta vale no Pauper ", "message": "Muito bom!", "name": " Ana   Maria "}"""))
            .hasStatus(HttpStatus.CREATED)
            .body().isEmpty()

        val saved = repository.findAll().single()
        assertThat(saved.usage).isEqualTo("ver se a carta vale no Pauper")
        assertThat(saved.message).isEqualTo("Muito bom!")
        assertThat(saved.name).isEqualTo("Ana Maria")
        assertThat(saved.thanksApproved).isFalse()
        assertThat(saved.createdAt).isEqualTo(NOW)
    }

    @Test
    fun `one answer is enough, and a blank name is no name`() {
        assertThat(post("""{"usage": "consultar no meio da partida", "name": "   "}""")).hasStatus(HttpStatus.CREATED)
        assertThat(post("""{"message": "Faltou o filtro por artista"}""")).hasStatus(HttpStatus.CREATED)

        assertThat(repository.findAll().map { listOf(it.usage, it.message, it.name) }).containsExactlyInAnyOrder(
            listOf("consultar no meio da partida", null, null),
            listOf(null, "Faltou o filtro por artista", null),
        )
    }

    @Test
    fun `needs text in one of the answers`() {
        for (body in listOf("""{}""", """{"usage": " ", "message": "\n", "name": "Ana"}""")) {
            assertThat(post(body)).hasStatus(HttpStatus.BAD_REQUEST)
                .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
                .bodyJson().extractingPath("$.detail").isEqualTo("Write something in usage or message")
        }
        assertThat(repository.count()).isZero()
    }

    @Test
    fun `rejects fields that are too long`() {
        val cases = mapOf(
            """{"usage": "${"a".repeat(2001)}"}""" to "usage must have at most 2000 characters",
            """{"message": "${"a".repeat(2001)}"}""" to "message must have at most 2000 characters",
            """{"message": "oi", "name": "${"a".repeat(61)}"}""" to "name must have at most 60 characters",
        )
        for ((body, detail) in cases) {
            assertThat(post(body)).hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().extractingPath("$.detail").isEqualTo(detail)
        }
        assertThat(post("""{"usage": "${"a".repeat(2000)}", "name": "${"a".repeat(60)}"}"""))
            .hasStatus(HttpStatus.CREATED)
    }

    @Test
    fun `a filled honeypot gets the usual answer, but nothing is stored`() {
        assertThat(post("""{"message": "compre agora", "website": "https://spam.example"}"""))
            .hasStatus(HttpStatus.CREATED)
        assertThat(repository.count()).isZero()
    }

    @Test
    fun `limits how many feedbacks one IP sends`() {
        repeat(3) { assertThat(post("""{"message": "feedback $it"}""")).hasStatus(HttpStatus.CREATED) }

        assertThat(post("""{"message": "mais um"}""")).hasStatus(HttpStatus.TOO_MANY_REQUESTS)
            .hasContentType(MediaType.APPLICATION_PROBLEM_JSON)
            .hasHeader(HttpHeaders.RETRY_AFTER, "3600") // the clock is fixed: the oldest expires in an hour
        assertThat(post("""{"message": "outra pessoa"}""", from = "198.51.100.7")).hasStatus(HttpStatus.CREATED)
        assertThat(repository.count()).isEqualTo(4)
    }

    @Test
    fun `invalid requests don't count toward the limit`() {
        repeat(5) { assertThat(post("""{"message": " "}""")).hasStatus(HttpStatus.BAD_REQUEST) }
        assertThat(post("""{"message": "agora sim"}""")).hasStatus(HttpStatus.CREATED)
    }

    @Test
    fun `malformed JSON and other methods are client errors`() {
        assertThat(post("""{"message": """)).hasStatus(HttpStatus.BAD_REQUEST)
        assertThat(mvc.get().uri("/api/feedback")).hasStatus(HttpStatus.METHOD_NOT_ALLOWED)
    }

    private fun post(json: String, from: String = ip) =
        mvc.post().uri("/api/feedback")
            .contentType(MediaType.APPLICATION_JSON)
            .content(json)
            .with { it.remoteAddr = from; it }

    @TestConfiguration
    class FixedClock {
        @Bean
        @Primary
        fun fixedClock(): Clock = Clock.fixed(NOW, ZoneOffset.UTC)
    }

    private companion object {
        val NOW: Instant = Instant.parse("2026-10-14T12:00:00Z")
        val NEXT_IP = AtomicInteger()
    }
}
