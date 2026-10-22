package com.victor.mtgcardsearch.card.repository

import com.victor.mtgcardsearch.card.domain.CardSort
import com.victor.mtgcardsearch.card.domain.CardSuggestion
import com.victor.mtgcardsearch.card.domain.CardSummary
import com.victor.mtgcardsearch.card.domain.ColorFilter
import com.victor.mtgcardsearch.card.domain.ColorMatch
import com.victor.mtgcardsearch.card.domain.SearchCriteria
import com.victor.mtgcardsearch.card.domain.SortDirection
import com.victor.mtgcardsearch.common.BilingualNameMatch
import com.victor.mtgcardsearch.common.escapeLike
import com.victor.mtgcardsearch.price.repository.ExchangeRateRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageImpl
import org.springframework.data.domain.PageRequest
import org.springframework.jdbc.core.RowMapper
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate
import org.springframework.stereotype.Repository
import tools.jackson.databind.json.JsonMapper
import tools.jackson.module.kotlin.readValue

/**
 * Card search with any combination of filters, as native SQL so each filter can use its Postgres
 * operator and index: pg_trgm for name / oracle text / type line (`<%`, ILIKE), JSONB containment
 * for colors and legality (`@>`, `<@`). All user input goes in as bind parameters. Names match in English
 * or in Portuguese ([BilingualNameMatch]).
 */
@Repository
class CardSearchRepository(
    private val jdbc: NamedParameterJdbcTemplate,
    private val jsonMapper: JsonMapper,
) {
    fun search(criteria: SearchCriteria, page: PageRequest): Page<CardSummary> {
        val params = MapSqlParameterSource()
        val where = whereClause(criteria, params)

        val total = jdbc.queryForObject("SELECT count(*) FROM cached_cards c $where", params, Long::class.java) ?: 0L
        if (total == 0L || page.offset >= total) return PageImpl(emptyList(), page, total)

        params.addValue("limit", page.pageSize).addValue("offset", page.offset)
        val rows = jdbc.query(
            "SELECT $SUMMARY_COLUMNS FROM cached_cards c ${BilingualNameMatch.JOIN} $where " +
                "ORDER BY ${orderBy(criteria)} LIMIT :limit OFFSET :offset",
            params,
            summaryMapper,
        )
        return PageImpl(rows, page, total)
    }

    /** Autocomplete: English or Portuguese names starting with [prefix], case- and accent-insensitive, alphabetical. */
    fun suggestByPrefix(prefix: String, limit: Int): List<CardSuggestion> {
        val params = MapSqlParameterSource("pattern", escapeLike(prefix) + "%").addValue("limit", limit)
        val matchedName = "CASE WHEN ${BilingualNameMatch.PREFIX_IS_PT} THEN t.printed_name ELSE c.name END"
        return jdbc.query(
            """
            SELECT $SUGGESTION_COLUMNS, ${BilingualNameMatch.PREFIX_IS_PT} AS matched_pt
            FROM cached_cards c ${BilingualNameMatch.JOIN}
            WHERE ${BilingualNameMatch.WHERE_PREFIX}
            ORDER BY f_unaccent(lower($matchedName)), c.id LIMIT :limit
            """.trimIndent(),
            params,
            suggestionMapper,
        )
    }

    /** Autocomplete: typo-tolerant matches on either name, best first (see [BilingualNameMatch.ORDER_BY]). */
    fun suggestByFuzzy(query: String, limit: Int): List<CardSuggestion> {
        val params = MapSqlParameterSource("query", query).addValue("limit", limit)
        return jdbc.query(
            """
            SELECT $SUGGESTION_COLUMNS, ${BilingualNameMatch.FUZZY_IS_PT} AS matched_pt
            FROM cached_cards c ${BilingualNameMatch.JOIN}
            WHERE ${BilingualNameMatch.WHERE}
            ORDER BY ${BilingualNameMatch.ORDER_BY}, c.id LIMIT :limit
            """.trimIndent(),
            params,
            suggestionMapper,
        )
    }

    private fun whereClause(criteria: SearchCriteria, params: MapSqlParameterSource): String {
        val conditions = mutableListOf<String>()

        criteria.name?.let {
            conditions += BilingualNameMatch.WHERE
            params.addValue("query", it)
        }
        if (criteria.textTerms.isNotEmpty()) {
            conditions += BilingualNameMatch.textWhere(criteria.textTerms.size)
            criteria.textTerms.forEachIndexed { i, term -> params.addValue("text$i", "%${escapeLike(term)}%") }
        }
        criteria.typeTerms.forEachIndexed { i, term ->
            conditions += "type_line ILIKE :type$i"
            params.addValue("type$i", "%${escapeLike(term)}%")
        }
        criteria.colors?.let { conditions += colorCondition("colors", "colors", it, params) }
        criteria.colorIdentity?.let { conditions += colorCondition("color_identity", "identity", it, params) }
        criteria.cmcMin?.let {
            conditions += "cmc >= :cmcMin"
            params.addValue("cmcMin", it)
        }
        criteria.cmcMax?.let {
            conditions += "cmc <= :cmcMax"
            params.addValue("cmcMax", it)
        }
        if (criteria.rarities.isNotEmpty()) {
            conditions += "rarity IN (:rarities)"
            params.addValue("rarities", criteria.rarities)
        }
        criteria.legality?.let {
            // @> with a literal object is what idx_cards_legalities (GIN) serves
            conditions += "legalities @> CAST(:legality AS jsonb)"
            params.addValue("legality", jsonMapper.writeValueAsString(mapOf(it.format to it.status)))
        }

        return if (conditions.isEmpty()) "" else conditions.joinToString(" AND ", prefix = "WHERE ")
    }

    private fun colorCondition(column: String, param: String, filter: ColorFilter, params: MapSqlParameterSource): String {
        params.addValue(param, jsonMapper.writeValueAsString(filter.colors))
        val value = "CAST(:$param AS jsonb)"
        // Colorless ("C") is always an exact match on []: "at least colorless" would match every card
        return when (if (filter.colorless) ColorMatch.EXACT else filter.match) {
            ColorMatch.EXACT -> "($column @> $value AND $column <@ $value)"
            ColorMatch.AT_LEAST -> "$column @> $value"
            ColorMatch.AT_MOST -> "$column <@ $value"
        }
    }

    private fun orderBy(criteria: SearchCriteria): String {
        val dir = if (criteria.direction == SortDirection.DESC) "DESC" else "ASC"
        val order = when (criteria.sort) {
            CardSort.RELEVANCE -> BilingualNameMatch.ORDER_BY
            // Always the English name: the Portuguese one is only there for some cards
            CardSort.NAME -> "c.name $dir"
            CardSort.CMC -> "c.cmc $dir NULLS LAST, c.name"
            CardSort.PRICE -> "c.price_usd $dir NULLS LAST, c.name"
            CardSort.RELEASED -> "c.released_at $dir NULLS LAST, c.name"
        }
        return "$order, c.id" // stable pagination
    }

    private val summaryMapper = RowMapper { rs, _ ->
        CardSummary(
            id = rs.getString("id"),
            name = rs.getString("name"),
            layout = rs.getString("layout"),
            manaCost = rs.getString("mana_cost"),
            typeLine = rs.getString("type_line"),
            cmc = rs.getBigDecimal("cmc"),
            colors = rs.getString("colors")?.let { jsonMapper.readValue<List<String>>(it) },
            rarity = rs.getString("rarity"),
            setCode = rs.getString("set_code"),
            releasedAt = rs.getObject("released_at", java.time.LocalDate::class.java),
            imageUrl = rs.getString("image_url"),
            artist = rs.getString("artist"),
            priceUsd = rs.getBigDecimal("price_usd"),
            priceBrl = rs.getBigDecimal("price_brl"),
            printedName = rs.getString("printed_name"),
        )
    }

    private val suggestionMapper = RowMapper { rs, _ ->
        CardSuggestion(
            id = rs.getString("id"),
            name = rs.getString("name"),
            typeLine = rs.getString("type_line"),
            manaCost = rs.getString("mana_cost"),
            printedName = rs.getString("printed_name"),
            matchedLang = if (rs.getBoolean("matched_pt")) "pt" else "en",
        )
    }

    private companion object {
        // Qualified: card_translations also has image_url, set_code and released_at (of the Portuguese printing)
        const val SUMMARY_COLUMNS = "c.id, c.name, c.layout, c.mana_cost, c.type_line, c.cmc, c.colors, c.rarity, " +
            "c.set_code, c.released_at, c.image_url, c.artist, c.price_usd, ${ExchangeRateRepository.PRICE_BRL_SQL}, t.printed_name"
        const val SUGGESTION_COLUMNS = "c.id, c.name, c.type_line, c.mana_cost, t.printed_name"
    }
}
