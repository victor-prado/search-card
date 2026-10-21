package com.victor.mtgcardsearch.common.api

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Lets the frontend (another origin: Quasar dev server, or its own host in production) call the API.
 * Without login, so no cookies/credentials. Read-only except for the feedback form and the usage report,
 * the only routes that take a POST (with a JSON body, hence the Content-Type header).
 */
@Configuration
class CorsConfig(
    /** `cors.allowed-origins` (env CORS_ALLOWED_ORIGINS), comma separated. */
    @Value("\${cors.allowed-origins}") private val allowedOrigins: List<String>,
) : WebMvcConfigurer {

    override fun addCorsMappings(registry: CorsRegistry) {
        val origins = allowedOrigins.map(String::trim).filter(String::isNotEmpty).toTypedArray()
        // The first matching mapping wins, so the specific route goes before /api/**
        registry.addMapping("/api/feedback")
            .allowedOrigins(*origins)
            .allowedMethods("POST", "OPTIONS")
            .allowedHeaders("Content-Type")
            .allowCredentials(false)
            .maxAge(3600)
        registry.addMapping("/api/usage")
            .allowedOrigins(*origins)
            .allowedMethods("POST", "OPTIONS")
            .allowedHeaders("Content-Type")
            .allowCredentials(false)
            .maxAge(3600)
        registry.addMapping("/api/**")
            .allowedOrigins(*origins)
            .allowedMethods("GET", "HEAD", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(false)
            .maxAge(3600)
    }
}
