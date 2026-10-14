package com.victor.mtgcardsearch.feedback.github

import com.victor.mtgcardsearch.feedback.service.FeedbackProperties
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.web.client.RestClient

@Configuration
class GitHubConfig {
    @Bean
    fun gitHubIssueClient(builder: RestClient.Builder, properties: FeedbackProperties): GitHubIssueClient =
        GitHubIssueClient.create(builder, properties.github)
}
