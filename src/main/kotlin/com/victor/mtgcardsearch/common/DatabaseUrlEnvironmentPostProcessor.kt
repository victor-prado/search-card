package com.victor.mtgcardsearch.common

import org.springframework.boot.EnvironmentPostProcessor
import org.springframework.boot.SpringApplication
import org.springframework.core.env.ConfigurableEnvironment
import org.springframework.core.env.MapPropertySource
import java.net.URI
import java.net.URLDecoder

/**
 * Render gives the database as `DATABASE_URL=postgresql://user:password@host:port/database` (a Blueprint
 * can't hand out host and port separately), which the JDBC driver doesn't accept. This turns it into
 * `spring.datasource.url` / `username` / `password`, ahead of application.properties. Without
 * `DATABASE_URL` (local development, tests) nothing changes. Registered in META-INF/spring.factories.
 */
class DatabaseUrlEnvironmentPostProcessor : EnvironmentPostProcessor {

    override fun postProcessEnvironment(environment: ConfigurableEnvironment, application: SpringApplication) {
        val url = environment.getProperty("DATABASE_URL")?.trim()?.ifEmpty { null } ?: return
        environment.propertySources.addFirst(MapPropertySource(SOURCE_NAME, datasourceProperties(url)))
    }

    companion object {
        const val SOURCE_NAME = "databaseUrl"

        /** `postgres(ql)://user:password@host[:port]/database[?params]` → Spring datasource properties. */
        fun datasourceProperties(databaseUrl: String): Map<String, Any> {
            if (databaseUrl.startsWith("jdbc:")) return mapOf("spring.datasource.url" to databaseUrl)

            val uri = URI(databaseUrl)
            require(uri.scheme == "postgres" || uri.scheme == "postgresql") {
                "DATABASE_URL must start with postgresql://, postgres:// or jdbc:"
            }
            require(!uri.host.isNullOrEmpty() && !uri.path.isNullOrEmpty() && uri.path != "/") {
                "DATABASE_URL must include a host and a database name"
            }
            val port = if (uri.port == -1) 5432 else uri.port
            val query = uri.rawQuery?.let { "?$it" }.orEmpty()

            val properties = mutableMapOf<String, Any>("spring.datasource.url" to "jdbc:postgresql://${uri.host}:$port${uri.rawPath}$query")
            uri.rawUserInfo?.split(":", limit = 2)?.let { parts ->
                properties["spring.datasource.username"] = decode(parts[0])
                parts.getOrNull(1)?.let { properties["spring.datasource.password"] = decode(it) }
            }
            return properties
        }

        private fun decode(value: String) = URLDecoder.decode(value, Charsets.UTF_8)
    }
}
