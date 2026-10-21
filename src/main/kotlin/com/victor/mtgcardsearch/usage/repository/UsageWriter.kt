package com.victor.mtgcardsearch.usage.repository

import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.sql.Date
import java.time.LocalDate

/** Adds the counts gathered in memory to the usage tables (V9), in batches. Only ever adds. */
@Repository
class UsageWriter(private val jdbc: JdbcTemplate) {

    @Transactional
    fun add(counts: UsageCounts) {
        jdbc.batchUpdate(ADD_DAILY, counts.daily.entries.toList(), BATCH) { ps, (key, value) ->
            ps.setDate(1, Date.valueOf(key.day)); ps.setString(2, key.metric); ps.setLong(3, value)
        }
        jdbc.batchUpdate(ADD_EVENT, counts.events.entries.toList(), BATCH) { ps, (key, value) ->
            ps.setDate(1, Date.valueOf(key.day)); ps.setString(2, key.name); ps.setString(3, key.props); ps.setLong(4, value)
        }
        jdbc.batchUpdate(ADD_CARD_VIEW, counts.cardViews.entries.toList(), BATCH) { ps, (key, value) ->
            ps.setDate(1, Date.valueOf(key.week)); ps.setString(2, key.cardId); ps.setLong(3, value)
        }
        jdbc.batchUpdate(ADD_ZERO_RESULT, counts.zeroResults.entries.toList(), BATCH) { ps, (key, value) ->
            ps.setDate(1, Date.valueOf(key.week)); ps.setString(2, key.mode); ps.setString(3, key.term); ps.setLong(4, value)
        }
    }

    /** Forgets the empty-result search terms of weeks before [week]. */
    fun deleteZeroResultsBefore(week: LocalDate): Int =
        jdbc.update("DELETE FROM usage_zero_results WHERE week < ?", Date.valueOf(week))

    private companion object {
        const val BATCH = 500
        const val ADD_DAILY = """
            INSERT INTO usage_daily (day, metric, value) VALUES (?, ?, ?)
            ON CONFLICT (day, metric) DO UPDATE SET value = usage_daily.value + EXCLUDED.value"""
        const val ADD_EVENT = """
            INSERT INTO usage_events (day, name, props, count) VALUES (?, ?, ?, ?)
            ON CONFLICT (day, name, props) DO UPDATE SET count = usage_events.count + EXCLUDED.count"""
        const val ADD_CARD_VIEW = """
            INSERT INTO usage_card_views (week, card_id, count) VALUES (?, ?, ?)
            ON CONFLICT (week, card_id) DO UPDATE SET count = usage_card_views.count + EXCLUDED.count"""
        const val ADD_ZERO_RESULT = """
            INSERT INTO usage_zero_results (week, mode, term, count) VALUES (?, ?, ?, ?)
            ON CONFLICT (week, mode, term) DO UPDATE SET count = usage_zero_results.count + EXCLUDED.count"""
    }
}

/** Counts not yet written, by row of each table. */
data class UsageCounts(
    val daily: Map<DailyKey, Long> = emptyMap(),
    val events: Map<EventKey, Long> = emptyMap(),
    val cardViews: Map<CardViewKey, Long> = emptyMap(),
    val zeroResults: Map<ZeroResultKey, Long> = emptyMap(),
) {
    fun isEmpty(): Boolean = daily.isEmpty() && events.isEmpty() && cardViews.isEmpty() && zeroResults.isEmpty()
}

data class DailyKey(val day: LocalDate, val metric: String)
data class EventKey(val day: LocalDate, val name: String, val props: String)
data class CardViewKey(val week: LocalDate, val cardId: String)
data class ZeroResultKey(val week: LocalDate, val mode: String, val term: String)
