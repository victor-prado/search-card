package com.victor.mtgcardsearch.card.repository

import com.victor.mtgcardsearch.card.domain.CardSort
import com.victor.mtgcardsearch.card.domain.CardSummary
import com.victor.mtgcardsearch.card.domain.ColorFilter
import com.victor.mtgcardsearch.card.domain.ColorMatch
import com.victor.mtgcardsearch.card.domain.SearchCriteria
import com.victor.mtgcardsearch.card.domain.SortDirection
import com.victor.mtgcardsearch.common.NameMatch
import com.victor.mtgcardsearch.common.escapeLike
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
 * for colors and legality (`@>`, `<@`). All user input goes in as bind parameters.
 */
@Repository
class CardSearchRepository(
    private val jdbc: NamedParameterJdbcTemplate,
    private val jsonMapper: JsonMapper,
) {
    fun search(criteria: SearchCriteria, page: PageRequest): Page<CardSummary> {
        val params = MapSqlParameterSource()
        val where = whereClause(criteria, params)

        val total = jdbc.queryForObject("SELECT count(*) FROM cached_cards $where", params, Long::class.java) ?: 0L
        if (total == 0L || page.offset >= total) return PageImpl(emptyList(), page, total)

        params.addValue("limit", page.pageSize).addValue("offset", page.offset)
        val rows = jdbc.query(
            "SELECT $SUMMARY_COLUMNS FROM cached_cards $where ORDER BY ${orderBy(criteria)} LIMIT :limit OFFSET :offset",
            params,
            summaryMapper,
        )
        return PageImpl(rows, page, total)
    }

    private fun whereClause(criteria: SearchCriteria, params: MapSqlParameterSource): String {
        val conditions = mutableListOf<String>()

        criteria.name?.let {
            conditions += NameMatch.WHERE
            params.addValue("query", it)
        }
        criteria.textTerms.forEachIndexed { i, term ->
            conditions += "oracle_text ILIKE :text$i"
            params.addValue("text$i", "%${escapeLike(term)}%")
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
            CardSort.RELEVANCE -> NameMatch.ORDER_BY
            CardSort.NAME -> "name $dir"
            CardSort.CMC -> "cmc $dir NULLS LAST, name"
            CardSort.PRICE -> "price_usd $dir NULLS LAST, name"
            CardSort.RELEASED -> "released_at $dir NULLS LAST, name"
        }
        return "$order, id" // stable pagination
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
        )
    }

    private companion object {
        const val SUMMARY_COLUMNS =
            "id, name, layout, mana_cost, type_line, cmc, colors, rarity, set_code, released_at, image_url, artist, price_usd"
    }
}
