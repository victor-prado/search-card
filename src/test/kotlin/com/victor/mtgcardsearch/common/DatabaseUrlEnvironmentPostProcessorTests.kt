package com.victor.mtgcardsearch.common

import com.victor.mtgcardsearch.common.DatabaseUrlEnvironmentPostProcessor.Companion.datasourceProperties
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.boot.SpringApplication
import org.springframework.mock.env.MockEnvironment

class DatabaseUrlEnvironmentPostProcessorTests {

    @Test
    fun `turns Render's connection string into JDBC url, user and password`() {
        assertThat(datasourceProperties("postgresql://mtg_user:s3cr%40t@dpg-abc123-a:5432/mtg_card_search")).isEqualTo(
            mapOf(
                "spring.datasource.url" to "jdbc:postgresql://dpg-abc123-a:5432/mtg_card_search",
                "spring.datasource.username" to "mtg_user",
                "spring.datasource.password" to "s3cr@t",
            ),
        )
    }

    @Test
    fun `defaults the port and keeps query parameters`() {
        assertThat(datasourceProperties("postgres://u:p@db.example.com/cards?sslmode=require")["spring.datasource.url"])
            .isEqualTo("jdbc:postgresql://db.example.com:5432/cards?sslmode=require")
    }

    @Test
    fun `passes a JDBC url through`() {
        assertThat(datasourceProperties("jdbc:postgresql://localhost:5432/searchcard"))
            .isEqualTo(mapOf("spring.datasource.url" to "jdbc:postgresql://localhost:5432/searchcard"))
    }

    @Test
    fun `rejects urls it can't connect with`() {
        assertThatThrownBy { datasourceProperties("mysql://u:p@host/db") }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { datasourceProperties("postgresql://u:p@host") }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `overrides application properties only when DATABASE_URL is set`() {
        val processor = DatabaseUrlEnvironmentPostProcessor()

        val local = MockEnvironment().withProperty("spring.datasource.url", "jdbc:postgresql://localhost/searchcard")
        processor.postProcessEnvironment(local, SpringApplication())
        assertThat(local.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://localhost/searchcard")

        val render = MockEnvironment()
            .withProperty("spring.datasource.url", "jdbc:postgresql://localhost/searchcard")
            .withProperty("DATABASE_URL", "postgresql://u:p@dpg-x-a/db")
        processor.postProcessEnvironment(render, SpringApplication())
        assertThat(render.getProperty("spring.datasource.url")).isEqualTo("jdbc:postgresql://dpg-x-a:5432/db")
        assertThat(render.getProperty("spring.datasource.username")).isEqualTo("u")
    }
}
