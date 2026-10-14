package com.victor.mtgcardsearch.feedback.api

import com.victor.mtgcardsearch.feedback.repository.FeedbackRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.web.server.LocalServerPort
import org.springframework.http.HttpStatusCode
import org.springframework.http.MediaType
import org.springframework.web.client.RestClient

/**
 * The rate limit behind Render's proxy, through the real Tomcat (server.forward-headers-strategy=native):
 * the client IP is the rightmost public address of X-Forwarded-For, the one the proxy appended, so
 * addresses the client puts in the header itself don't get it a fresh count.
 */
@SpringBootTest(
    webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
    properties = ["feedback.rate-limit.max=2"],
)
class FeedbackClientIpTests(
    @LocalServerPort private val port: Int,
    @Autowired private val repository: FeedbackRepository,
) {
    private val client = RestClient.create("http://localhost:$port")

    @AfterEach
    fun cleanUp() = repository.deleteAll()

    @Test
    fun `a spoofed X-Forwarded-For doesn't reset the count`() {
        // The test client connects from 127.0.0.1, a private address like Render's proxy
        assertThat(post("192.0.2.10")).isEqualTo(HttpStatusCode.valueOf(201))
        assertThat(post("192.0.2.10")).isEqualTo(HttpStatusCode.valueOf(201))
        assertThat(post("198.51.100.1, 192.0.2.10")).isEqualTo(HttpStatusCode.valueOf(429))
        assertThat(post("198.51.100.2, 10.0.0.5, 192.0.2.10, 10.0.0.6")).isEqualTo(HttpStatusCode.valueOf(429))

        assertThat(post("192.0.2.10, 192.0.2.20")).isEqualTo(HttpStatusCode.valueOf(201))
        assertThat(repository.count()).isEqualTo(3)
    }

    private fun post(forwardedFor: String): HttpStatusCode =
        client.post().uri("/api/feedback")
            .header("X-Forwarded-For", forwardedFor)
            .contentType(MediaType.APPLICATION_JSON)
            .body("""{"message": "oi"}""")
            .exchange { _, response -> response.statusCode }
}
