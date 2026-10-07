package com.victor.mtgcardsearch.common.api

import org.springframework.beans.factory.annotation.Value
import org.springframework.context.annotation.Configuration
import org.springframework.web.servlet.config.annotation.CorsRegistry
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer

/**
 * Lets the frontend (another origin: Quasar dev server, or its own host in production) call the API.
 * Read-only API without login: only GET, and no cookies/credentials.
 */
@Configuration
class CorsConfig(
    /** `cors.allowed-origins` (env CORS_ALLOWED_ORIGINS), comma separated. */
    @Value("\${cors.allowed-origins}") private val allowedOrigins: List<String>,
) : WebMvcConfigurer {

    override fun addCorsMappings(registry: CorsRegistry) {
        registry.addMapping("/api/**")
            .allowedOrigins(*allowedOrigins.map(String::trim).filter(String::isNotEmpty).toTypedArray())
            .allowedMethods("GET", "HEAD", "OPTIONS")
            .allowedHeaders("*")
            .allowCredentials(false)
            .maxAge(3600)
    }
}
