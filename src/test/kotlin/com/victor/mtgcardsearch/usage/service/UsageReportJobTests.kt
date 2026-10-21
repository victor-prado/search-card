package com.victor.mtgcardsearch.usage.service

import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.entry
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.transaction.annotation.Transactional
import java.time.LocalDate

/** The weekly report reads last week's totals from the database (rolled back after each test). */
@SpringBootTest
@Transactional
class UsageReportJobTests(
    @Autowired private val job: UsageReportJob,
    @Autowired private val jdbc: JdbcTemplate,
) {
    @Test
    fun `reads the week before today's, Monday to Sunday`() {
        // Wednesday 2026-10-21: the report is about 12–18 October
        jdbc.update("INSERT INTO usage_daily VALUES ('2026-10-12', 'visit.week_first', 3), ('2026-10-18', 'visit.week_first', 2)")
        jdbc.update("INSERT INTO usage_daily VALUES ('2026-10-11', 'visit.week_first', 7), ('2026-10-19', 'visit.week_first', 100)")
        jdbc.update("INSERT INTO usage_events VALUES ('2026-10-13', 'search_outcome', 'mode=name;outcome=clicked;position=1', 4)")
        jdbc.update("INSERT INTO usage_card_views VALUES ('2026-10-12', 'no-such-card', 9)")
        jdbc.update("INSERT INTO usage_zero_results VALUES ('2026-10-12', 'name', 'qwxzyvv', 2), ('2026-10-19', 'name', 'later', 5)")

        val report = job.build(LocalDate.of(2026, 10, 21))

        assertThat(report.week).isEqualTo(LocalDate.of(2026, 10, 12))
        assertThat(report.daily).containsExactly(entry("visit.week_first", 5L))
        assertThat(report.previousDaily).containsExactly(entry("visit.week_first", 7L))
        assertThat(report.events.single().props).containsExactly(entry("mode", "name"), entry("outcome", "clicked"), entry("position", "1"))
        assertThat(report.topCards).containsExactly("no-such-card" to 9L) // not in the catalog: its id
        assertThat(report.zeroResults.map { it.term }).containsExactly("qwxzyvv")
    }
}
