package com.victor.mtgcardsearch.usage.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.sql.Date
import java.time.LocalDate

/** Reads the usage tables (V9) for the weekly report: totals of a week, from its Monday. */
@Repository
@Transactional(readOnly = true)
class UsageReader(private val jdbc: JdbcTemplate) {

    /** Sum of each daily metric over the seven days from [week]. */
    fun dailyTotals(week: LocalDate): Map<String, Long> =
        jdbc.query(
            "SELECT metric, SUM(value) FROM usage_daily WHERE day BETWEEN ? AND ? GROUP BY metric",
            { rs, _ -> rs.getString(1) to rs.getLong(2) },
            Date.valueOf(week), Date.valueOf(week.plusDays(6)),
        ).toMap()

    /** Each event and its properties over the seven days from [week], with its count. */
    fun events(week: LocalDate): List<EventCount> =
        jdbc.query(
            "SELECT name, props, SUM(count) FROM usage_events WHERE day BETWEEN ? AND ? GROUP BY name, props",
            { rs, _ -> EventCount(rs.getString(1), parseProps(rs.getString(2)), rs.getLong(3)) },
            Date.valueOf(week), Date.valueOf(week.plusDays(6)),
        )

    /** The [limit] cards opened most in [week], with their name when the card is still in the catalog. */
    fun topCards(week: LocalDate, limit: Int): List<Pair<String, Long>> =
        jdbc.query(
            """
            SELECT COALESCE(c.name, v.card_id), v.count
            FROM usage_card_views v LEFT JOIN cached_cards c ON c.id = v.card_id
            WHERE v.week = ? ORDER BY v.count DESC, 1 LIMIT ?
            """,
            { rs, _ -> rs.getString(1) to rs.getLong(2) },
            Date.valueOf(week), limit,
        )

    /** The [limit] terms most searched without result in [week], with their mode. */
    fun topZeroResults(week: LocalDate, limit: Int): List<ZeroResultCount> =
        jdbc.query(
            "SELECT mode, term, count FROM usage_zero_results WHERE week = ? ORDER BY count DESC, term LIMIT ?",
            { rs, _ -> ZeroResultCount(rs.getString(1), rs.getString(2), rs.getLong(3)) },
            Date.valueOf(week), limit,
        )

    private fun parseProps(props: String): Map<String, String> =
        if (props.isEmpty()) emptyMap()
        else props.split(';').associate { it.substringBefore('=') to it.substringAfter('=') }
}

data class EventCount(val name: String, val props: Map<String, String>, val count: Long)

data class ZeroResultCount(val mode: String, val term: String, val count: Long)
