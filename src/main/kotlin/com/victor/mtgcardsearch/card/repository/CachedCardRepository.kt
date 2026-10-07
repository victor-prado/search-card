package com.victor.mtgcardsearch.card.repository

import com.victor.mtgcardsearch.card.domain.CachedCard
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.NativeQuery

interface CachedCardRepository : JpaRepository<CachedCard, String>, JpaSpecificationExecutor<CachedCard> {

    /**
     * Typo-tolerant name search with pg_trgm word similarity (`<%`, default threshold 0.6), so a query
     * matches a word inside a longer name ("bolt" → "Lightning Bolt", "blak lotus" → "Black Lotus").
     * Served by idx_cards_name_trgm. The pageable's sort is ignored; ranking, tuned on the real catalog:
     * exact name, then names starting with the query, then whole-name similarity, then word similarity.
     */
    @NativeQuery(
        value = """
            SELECT * FROM cached_cards
            WHERE :query <% name
            ORDER BY lower(name) = lower(:query) DESC,
                starts_with(lower(name), lower(:query)) DESC,
                similarity(:query, name) DESC,
                word_similarity(:query, name) DESC,
                name
        """,
        countQuery = "SELECT count(*) FROM cached_cards WHERE :query <% name",
    )
    fun findByNameFuzzy(query: String, pageable: Pageable): Page<CachedCard>

    /** Autocomplete: names starting with [prefix], case-insensitive, alphabetical. Served by idx_cards_name_trgm. */
    fun findByNamePrefix(prefix: String, limit: Int): List<CardNameView> =
        findByNameLikePattern(escapeLike(prefix) + "%", limit)

    @NativeQuery("SELECT id, name FROM cached_cards WHERE name ILIKE :pattern ORDER BY name LIMIT :limit")
    fun findByNameLikePattern(pattern: String, limit: Int): List<CardNameView>

    fun findByOracleId(oracleId: String): CachedCard?

    private fun escapeLike(value: String): String =
        value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")
}

/** Just what autocomplete needs — avoids loading the whole row. */
interface CardNameView {
    val id: String
    val name: String
}
