package com.victor.mtgcardsearch.feedback.github

import com.victor.mtgcardsearch.feedback.service.FeedbackProperties
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Test
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.test.json.JsonCompareMode
import org.springframework.test.web.client.MockRestServiceServer
import org.springframework.test.web.client.match.MockRestRequestMatchers.content
import org.springframework.test.web.client.match.MockRestRequestMatchers.header
import org.springframework.test.web.client.match.MockRestRequestMatchers.method
import org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo
import org.springframework.test.web.client.response.MockRestResponseCreators.withStatus
import org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess
import org.springframework.web.client.RestClient
import org.springframework.web.client.RestClientResponseException

class GitHubIssueClientTests {
    private val github = FeedbackProperties.GitHub("token-123", "victor/feedback", "https://api.github.test")
    private val builder = RestClient.builder()
    private val server = MockRestServiceServer.bindTo(builder).build()
    private val client = GitHubIssueClient(GitHubIssueClient.configure(builder, github).build(), github.repo)

    @AfterEach
    fun verify() = server.verify()

    @Test
    fun `creates the issue with GitHub's headers and returns its number`() {
        server.expect(requestTo("https://api.github.test/repos/victor/feedback/issues"))
            .andExpect(method(HttpMethod.POST))
            .andExpect(header(HttpHeaders.AUTHORIZATION, "Bearer token-123"))
            .andExpect(header(HttpHeaders.ACCEPT, "application/vnd.github+json"))
            .andExpect(header("X-GitHub-Api-Version", "2022-11-28"))
            .andExpect(content().json("""{"title": "Feedback 7", "body": "corpo"}""", JsonCompareMode.STRICT))
            .andRespond(withSuccess("""{"number": 42, "id": 1, "title": "Feedback 7"}""", MediaType.APPLICATION_JSON))

        assertThat(client.createIssue("Feedback 7", "corpo")).isEqualTo(42)
    }

    @Test
    fun `an HTTP error is an exception`() {
        server.expect(requestTo("https://api.github.test/repos/victor/feedback/issues"))
            .andRespond(withStatus(HttpStatus.UNAUTHORIZED))

        assertThatThrownBy { client.createIssue("Feedback 7", "corpo") }
            .isInstanceOf(RestClientResponseException::class.java)
    }

    @Test
    fun `is configured only with a token and an owner-slash-name repo, and never prints the token`() {
        assertThat(github.isConfigured()).isTrue()
        assertThat(FeedbackProperties.GitHub().isConfigured()).isFalse()
        assertThat(FeedbackProperties.GitHub(token = "t").isConfigured()).isFalse()
        assertThat(FeedbackProperties.GitHub(repo = "victor/feedback").isConfigured()).isFalse()
        assertThat(FeedbackProperties.GitHub("t", "https://github.com/victor/feedback").isConfigured()).isFalse()
        assertThat(github.toString()).doesNotContain("token-123")
    }
}
