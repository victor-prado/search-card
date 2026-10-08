package com.victor.mtgcardsearch.card.repository

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.common.NameMatch
import com.victor.mtgcardsearch.common.escapeLike
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.NativeQuery

interface CachedCardRepository : JpaRepository<CachedCard, String>, JpaSpecificationExecutor<CachedCard> {

    /**
     * Typo-tolerant name search ("bolt" → "Lightning Bolt", "blak lotus" → "Black Lotus"), best matches
     * first (see [NameMatch]). The pageable's sort is ignored.
     */
    @NativeQuery(
        value = "SELECT * FROM cached_cards WHERE ${NameMatch.WHERE} ORDER BY ${NameMatch.ORDER_BY}",
        countQuery = "SELECT count(*) FROM cached_cards WHERE ${NameMatch.WHERE}",
    )
    fun findByNameFuzzy(query: String, pageable: Pageable): Page<CachedCard>

    /** Autocomplete: names starting with [prefix], case-insensitive, alphabetical. Served by idx_cards_name_trgm. */
    fun findByNamePrefix(prefix: String, limit: Int): List<CardNameView> =
        findByNameLikePattern(escapeLike(prefix) + "%", limit)

    @NativeQuery("SELECT $NAME_VIEW_COLUMNS FROM cached_cards WHERE name ILIKE :pattern ORDER BY name LIMIT :limit")
    fun findByNameLikePattern(pattern: String, limit: Int): List<CardNameView>

    /** Like [findByNameFuzzy], but only what autocomplete shows. */
    @NativeQuery("SELECT $NAME_VIEW_COLUMNS FROM cached_cards WHERE ${NameMatch.WHERE} ORDER BY ${NameMatch.ORDER_BY} LIMIT :limit")
    fun findNamesByFuzzy(query: String, limit: Int): List<CardNameView>

    fun findByOracleId(oracleId: String): CachedCard?
}

/** Just what autocomplete needs — avoids loading the whole row. */
interface CardNameView {
    val id: String
    val name: String
    val typeLine: String?
    val manaCost: String?
}

/** Columns of [CardNameView]; aliases quoted so Postgres keeps the camelCase property names. */
private const val NAME_VIEW_COLUMNS = """id, name, type_line AS "typeLine", mana_cost AS "manaCost""""
