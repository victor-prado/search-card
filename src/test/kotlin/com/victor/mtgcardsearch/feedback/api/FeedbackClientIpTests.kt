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
 * Which IP the rate limit counts, through the real Tomcat. On Render: CF-Connecting-IP, written by
 * Cloudflare. Without it (local development): the connection address, where the RemoteIpValve
 * (server.forward-headers-strategy=native) takes the rightmost public X-Forwarded-For entry, so entries
 * the client adds itself don't get it a fresh count.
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
    fun `on Render, the count follows CF-Connecting-IP, not the Cloudflare server in X-Forwarded-For`() {
        // What Render delivered: the same person, a different Cloudflare server each time
        assertThat(post("203.0.113.9, 104.23.1.1", cfConnectingIp = "203.0.113.9")).isEqualTo(HttpStatusCode.valueOf(201))
        assertThat(post("203.0.113.9, 172.68.2.2", cfConnectingIp = "203.0.113.9")).isEqualTo(HttpStatusCode.valueOf(201))
        assertThat(post("203.0.113.9, 162.158.3.3", cfConnectingIp = "203.0.113.9")).isEqualTo(HttpStatusCode.valueOf(429))

        assertThat(post("198.51.100.4, 104.23.1.1", cfConnectingIp = "198.51.100.4")).isEqualTo(HttpStatusCode.valueOf(201))
    }

    @Test
    fun `a malformed CF-Connecting-IP falls back to the connection address`() {
        assertThat(post("192.0.2.30", cfConnectingIp = "not an ip")).isEqualTo(HttpStatusCode.valueOf(201))
        assertThat(post("192.0.2.30", cfConnectingIp = "<script>")).isEqualTo(HttpStatusCode.valueOf(201))
        assertThat(post("192.0.2.30")).isEqualTo(HttpStatusCode.valueOf(429))
    }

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

    private fun post(forwardedFor: String, cfConnectingIp: String? = null): HttpStatusCode =
        client.post().uri("/api/feedback")
            .header("X-Forwarded-For", forwardedFor)
            .headers { if (cfConnectingIp != null) it.set("CF-Connecting-IP", cfConnectingIp) }
            .contentType(MediaType.APPLICATION_JSON)
            .body("""{"message": "oi"}""")
            .exchange { _, response -> response.statusCode }
}
