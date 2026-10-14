package com.victor.mtgcardsearch.feedback.github

import com.fasterxml.jackson.annotation.JsonIgnoreProperties
import com.victor.mtgcardsearch.feedback.service.FeedbackProperties
import org.springframework.http.HttpHeaders
import org.springframework.http.client.SimpleClientHttpRequestFactory
import org.springframework.web.client.RestClient
import org.springframework.web.client.body
import java.time.Duration

/** Opens issues in the feedback repository (`POST /repos/{owner}/{repo}/issues`). */
class GitHubIssueClient(private val restClient: RestClient, private val repo: String) {

    /** Creates an issue and returns its number; throws on any HTTP error. */
    fun createIssue(title: String, body: String): Int {
        val created = restClient.post().uri("/repos/$repo/issues")
            .body(mapOf("title" to title, "body" to body))
            .retrieve()
            .body<CreatedIssue>()
        return created?.number ?: error("GitHub returned an empty body")
    }

    /** GitHub answers with the whole issue; only its number matters. */
    @JsonIgnoreProperties(ignoreUnknown = true)
    internal data class CreatedIssue(val number: Int)

    companion object {
        /** The client the app uses: [configure] plus short timeouts, so a slow GitHub never holds a thread for long. */
        fun create(builder: RestClient.Builder, github: FeedbackProperties.GitHub): GitHubIssueClient {
            val timeouts = SimpleClientHttpRequestFactory().apply {
                setConnectTimeout(Duration.ofSeconds(10))
                setReadTimeout(Duration.ofSeconds(20))
            }
            return GitHubIssueClient(configure(builder.requestFactory(timeouts), github).build(), github.repo)
        }

        /** Base URL and the headers GitHub's REST API asks for (token, JSON media type, API version). */
        fun configure(builder: RestClient.Builder, github: FeedbackProperties.GitHub): RestClient.Builder =
            builder
                .baseUrl(github.baseUrl)
                .defaultHeader(HttpHeaders.AUTHORIZATION, "Bearer ${github.token}")
                .defaultHeader(HttpHeaders.ACCEPT, "application/vnd.github+json")
                .defaultHeader("X-GitHub-Api-Version", "2022-11-28")
                .defaultHeader(HttpHeaders.USER_AGENT, "mtg-card-search")
    }
}
