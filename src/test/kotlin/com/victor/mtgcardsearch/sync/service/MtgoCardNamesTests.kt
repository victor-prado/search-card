package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.NamedCard
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class MtgoCardNamesTests {
    private val catalog = mapOf(
        "Counterspell" to "counterspell",
        "Delver of Secrets // Insectile Aberration" to "delver",
        "Wear // Tear" to "wear-tear",
        "Spider-Man, Web-Slinger" to "spider-man",
    )
    private val asked = mutableListOf<String>()
    private var answer: (String) -> NamedCard? = { null }
    private val names = MtgoCardNames(catalog) { asked += it; answer(it) }

    @Test
    fun `matches the whole name, without caring for case`() {
        assertThat(names.oracleId("Counterspell")).isEqualTo("counterspell")
        assertThat(names.oracleId("counterspell ")).isEqualTo("counterspell")
        assertThat(asked).isEmpty()
    }

    @Test
    fun `matches a card with faces by its front`() {
        assertThat(names.oracleId("Delver of Secrets")).isEqualTo("delver")
    }

    @Test
    fun `matches a split card written with a slash`() {
        assertThat(names.oracleId("Wear/Tear")).isEqualTo("wear-tear")
    }

    @Test
    fun `asks Scryfall once for a name the catalog does not have, and takes its printed name`() {
        answer = { NamedCard("spider-man", "Spider-Man, Web-Slinger", "Darval, Whose Web Protects") }

        assertThat(names.oracleId("Darval, Whose Web Protects")).isEqualTo("spider-man")
        assertThat(names.oracleId("Darval, Whose Web Protects")).isEqualTo("spider-man")
        assertThat(asked).containsExactly("Darval, Whose Web Protects")
    }

    @Test
    fun `does not take a close card that is not the same name`() {
        answer = { NamedCard("counterspell", "Counterspell") }

        assertThat(names.oracleId("Counterspel of Doom")).isNull()
    }

    @Test
    fun `does not take a card outside the catalog`() {
        answer = { NamedCard("lotus", "Black Lotus") }

        assertThat(names.oracleId("Black Lotus")).isNull()
    }

    @Test
    fun `a name Scryfall does not know is left out`() {
        assertThat(names.oracleId("Not a Card")).isNull()
    }
}
