package com.victor.mtgcardsearch.card.domain

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import java.math.BigDecimal

class SearchCriteriaTests {

    @Test
    fun `no params means no filters, sorted by name`() {
        val criteria = SearchCriteria.of()

        assertThat(criteria).isEqualTo(SearchCriteria())
        assertThat(criteria.sort).isEqualTo(CardSort.NAME)
        assertThat(criteria.direction).isEqualTo(SortDirection.ASC)
    }

    @Test
    fun `a name query defaults to relevance order`() {
        assertThat(SearchCriteria.of(q = "  bolt ").let { it.name to it.sort }).isEqualTo("bolt" to CardSort.RELEVANCE)
        assertThat(SearchCriteria.of(q = "bolt", sort = "price", dir = "DESC").let { it.sort to it.direction })
            .isEqualTo(CardSort.PRICE to SortDirection.DESC)
    }

    @Test
    fun `splits text into terms, keeping quoted phrases together`() {
        assertThat(SearchCriteria.of(text = """draw a card "enters the battlefield" """).textTerms)
            .containsExactly("draw", "a", "card", "enters the battlefield")
        assertThat(SearchCriteria.of(type = "Legendary  Creature").typeTerms).containsExactly("Legendary", "Creature")
        assertThat(SearchCriteria.of(text = "   ").textTerms).isEmpty()
    }

    @Test
    fun `parses colors from repeated params, comma lists or letters, in WUBRG order`() {
        assertThat(SearchCriteria.of(colors = listOf("g", "W,u")).colors)
            .isEqualTo(ColorFilter(setOf("W", "U", "G"), ColorMatch.AT_LEAST))
        assertThat(SearchCriteria.of(identity = listOf("ur")).colorIdentity)
            .isEqualTo(ColorFilter(setOf("U", "R"), ColorMatch.AT_MOST))
        assertThat(SearchCriteria.of(colors = listOf("R"), colorMatch = "exact").colors?.match).isEqualTo(ColorMatch.EXACT)
        assertThat(SearchCriteria.of(colors = listOf("C")).colors?.colorless).isTrue()
        assertThat(SearchCriteria.of(colors = listOf("", " ")).colors).isNull()
    }

    @Test
    fun `defaults legality to legal when a format is given`() {
        assertThat(SearchCriteria.of(format = "Commander").legality).isEqualTo(LegalityFilter("commander", "legal"))
        assertThat(SearchCriteria.of(format = "vintage", legality = "RESTRICTED").legality)
            .isEqualTo(LegalityFilter("vintage", "restricted"))
        assertThat(SearchCriteria.of(legality = "banned").legality).isNull() // legality alone means nothing
    }

    @Test
    fun `normalizes rarities`() {
        assertThat(SearchCriteria.of(rarity = listOf("Rare,mythic")).rarities).containsExactlyInAnyOrder("rare", "mythic")
    }

    @Test
    fun `rejects invalid values with a clear message`() {
        assertInvalid("color 'X'") { SearchCriteria.of(colors = listOf("X")) }
        assertInvalid("cannot be combined") { SearchCriteria.of(colors = listOf("C", "U")) }
        assertInvalid("color match 'some'") { SearchCriteria.of(colors = listOf("U"), colorMatch = "some") }
        assertInvalid("rarity 'epic'") { SearchCriteria.of(rarity = listOf("epic")) }
        assertInvalid("format") { SearchCriteria.of(format = "commander'; drop table") }
        assertInvalid("legality 'maybe'") { SearchCriteria.of(format = "modern", legality = "maybe") }
        assertInvalid("sort 'power'") { SearchCriteria.of(sort = "power") }
        assertInvalid("dir 'up'") { SearchCriteria.of(dir = "up") }
        assertInvalid("relevance") { SearchCriteria.of(sort = "relevance") }
        assertInvalid("cmcMin") { SearchCriteria.of(cmcMin = BigDecimal(5), cmcMax = BigDecimal(2)) }
    }

    private fun assertInvalid(message: String, block: () -> Unit) {
        assertThatThrownBy(block).isInstanceOf(IllegalArgumentException::class.java).hasMessageContaining(message)
    }
}
