package com.victor.mtgcardsearch.feedback.github

import com.victor.mtgcardsearch.feedback.repository.FeedbackRepository
import com.victor.mtgcardsearch.feedback.service.FeedbackProperties
import com.victor.mtgcardsearch.feedback.service.FeedbackSubmitted
import org.assertj.core.api.Assertions.assertThat
import org.hamcrest.Matchers.containsString
import org.hamcrest.Matchers.startsWith
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.test.context.TestConfiguration
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Primary
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.web.client.ExpectedCount.never
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withServerError
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.web.client.RestClient
import java.time.Duration
import java.time.Instant

/**
 * The copy to GitHub end to end: POST /api/feedback → commit → issue, on another thread. Not
 * @Transactional, since the copy only happens after a commit; the rows are deleted after each test.
 */
@SpringBootTest(
    properties = [
        "feedback.github.token=token-123",
        "feedback.github.repo=victor/feedback",
        "feedback.github.base-url=https://api.github.test",
    ],
)
@AutoConfigureMockMvc
class FeedbackIssueNotifierTests(
    @Autowired private val mvc: MockMvcTester,
    @Autowired private val repository: FeedbackRepository,
    @Autowired private val server: MockRestServiceServer,
) {
    @AfterEach
    fun cleanUp() {
        server.reset()
        repository.deleteAll()
    }

    @Test
    fun `each stored feedback becomes an issue after the response`() {
        server.expect(requestTo("https://api.github.test/repos/victor/feedback/issues"))
            .andExpect(jsonPath("$.title").value(startsWith("Feedback ")))
            .andExpect(jsonPath("$.body").value(containsString("Faltou o filtro por artista")))
            .andRespond(withSuccess("""{"number": 1}""", MediaType.APPLICATION_JSON))

        assertThat(post("""{"message": "Faltou o filtro por artista", "name": "Ana"}""")).hasStatus(HttpStatus.CREATED)

        server.verify(Duration.ofSeconds(5))
    }

    @Test
    fun `GitHub failing doesn't touch the answer or the stored feedback`() {
        server.expect(requestTo("https://api.github.test/repos/victor/feedback/issues")).andRespond(withServerError())

        assertThat(post("""{"message": "oi"}""")).hasStatus(HttpStatus.CREATED)

        server.verify(Duration.ofSeconds(5))
        assertThat(repository.findAll().map { it.message }).containsExactly("oi")
    }

    @Test
    fun `nothing is copied when the copy is off`() {
        val builder = RestClient.builder()
        val offServer = MockRestServiceServer.bindTo(builder).build()
        offServer.expect(never(), requestTo("https://api.github.test/repos/victor/feedback/issues"))
        val off = FeedbackIssueNotifier(
            GitHubIssueClient(builder.build(), "victor/feedback"),
            FeedbackProperties(FeedbackProperties.RateLimit(5, Duration.ofHours(1))),
        )

        off.onFeedback(FeedbackSubmitted(1, null, "oi", null, Instant.now()))

        offServer.verify()
    }

    private fun post(json: String) =
        mvc.post().uri("/api/feedback").contentType(MediaType.APPLICATION_JSON).content(json)
            .with { it.remoteAddr = "192.0.2.${(1..250).random()}"; it }

    @TestConfiguration
    class MockGitHub {
        private val builder = RestClient.builder()

        @Bean
        fun gitHubServer(): MockRestServiceServer = MockRestServiceServer.bindTo(builder).build()

        @Bean
        @Primary
        fun mockGitHubIssueClient(properties: FeedbackProperties, gitHubServer: MockRestServiceServer): GitHubIssueClient =
            GitHubIssueClient(GitHubIssueClient.configure(builder, properties.github).build(), properties.github.repo)
    }
}
