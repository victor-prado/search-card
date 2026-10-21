package com.victor.mtgcardsearch.usage.api

import com.victor.mtgcardsearch.usage.service.UsageCounter
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.entry
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpStatus
import org.springframework.http.MediaType
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional
import java.sql.Date
import java.util.concurrent.atomic.AtomicInteger

/**
 * Usage metrics end to end: POST /api/usage and the counts the card API keeps, flushed into the test
 * database by hand and rolled back after each test.
 */
@SpringBootTest(properties = ["usage.rate-limit.max=3", "usage.rate-limit.window=1h"])
@AutoConfigureMockMvc
@Transactional
class UsageApiTests(
    @Autowired private val mvc: MockMvcTester,
    @Autowired private val counter: UsageCounter,
    @Autowired private val jdbc: JdbcTemplate,
) {
    // The rate limiter lives across tests (same context): each test reports from its own IP
    private val ip = "198.51.100.${NEXT_IP.incrementAndGet()}"

    @BeforeEach
    fun forgetEarlierCounts() = counter.flush() // into this test's transaction, rolled back with it

    @Test
    fun `adds up a browser's visit`() {
        assertThat(post("""{"visit": {"firstThisWeek": true, "visitedLastWeek": true, "firstEver": false}}""")).hasStatus(HttpStatus.NO_CONTENT)
        assertThat(post("""{"visit": {"firstThisWeek": true, "visitedLastWeek": false, "firstEver": true}}""", ip = "$ip.2")).hasStatus(HttpStatus.NO_CONTENT)
        assertThat(post("""{"visit": {}}""", ip = "$ip.3")).hasStatus(HttpStatus.NO_CONTENT)
        counter.flush()

        assertThat(daily()).containsOnly(
            entry("visit.daily", 3L), entry("visit.week_first", 2L), entry("visit.week_returning", 1L), entry("visit.first_ever", 1L),
        )
    }

    @Test
    fun `keeps only events on the list, as text-plain too`() {
        val body = """{"events": [
            {"name": "search_outcome", "props": {"outcome": "clicked", "position": "1", "mode": "name"}},
            {"name": "search_outcome", "props": {"mode": "name", "position": "1", "outcome": "clicked"}},
            {"name": "search_outcome", "props": {"outcome": "clicked", "query": "lightning bolt"}},
            {"name": "page_view"},
            {"name": "detail_lang_pt"}
        ]}"""
        assertThat(post(body, MediaType.TEXT_PLAIN)).hasStatus(HttpStatus.NO_CONTENT)
        counter.flush()

        val events = jdbc.query("SELECT name, props, count FROM usage_events WHERE day = ?", { rs, _ ->
            Triple(rs.getString(1), rs.getString(2), rs.getLong(3))
        }, Date.valueOf(counter.today()))
        assertThat(events).containsExactlyInAnyOrder(
            Triple("search_outcome", "mode=name;outcome=clicked;position=1", 2L),
            Triple("detail_lang_pt", "", 1L),
        )
    }

    @Test
    fun `rejects a malformed body and too many events`() {
        assertThat(post("not json")).hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson().extractingPath("$.detail").isEqualTo("The body must be a JSON object with visit and/or events")
        val many = (1..51).joinToString(",", "[", "]") { """{"name": "detail_lang_pt"}""" }
        assertThat(post("""{"events": $many}""")).hasStatus(HttpStatus.BAD_REQUEST)
            .bodyJson().extractingPath("$.detail").isEqualTo("events must have at most 50 items")
    }

    @Test
    fun `limits the reports from one IP`() {
        repeat(3) { assertThat(post("""{"events": []}""")).hasStatus(HttpStatus.NO_CONTENT) }
        assertThat(post("""{"events": []}""")).hasStatus(HttpStatus.TOO_MANY_REQUESTS)
            .containsHeader(HttpHeaders.RETRY_AFTER)
        assertThat(post("""{"events": []}""", ip = "$ip.9")).hasStatus(HttpStatus.NO_CONTENT)
    }

    @Test
    fun `counts searches by mode, and the terms of empty ones without filters`() {
        assertThat(mvc.get().uri("/api/cards/search?q={q}", "Qwxzyvv  Ãxqz")).hasStatusOk()
        assertThat(mvc.get().uri("/api/cards/search?q={q}&page=1", "Qwxzyvv  Ãxqz")).hasStatusOk() // same search, next page
        assertThat(mvc.get().uri("/api/cards/search?text=zzqqxx")).hasStatusOk()
        assertThat(mvc.get().uri("/api/cards/search?q=Qwxzyvv&colors=U")).hasStatusOk() // a filter: no term
        assertThat(mvc.get().uri("/api/cards/search?colors=U&type=qwxzyvv")).hasStatusOk()
        assertThat(mvc.get().uri("/api/cards/search?colors=U&size=1")).hasStatusOk() // the phone sheet's live count
        counter.flush()

        assertThat(daily()).contains(
            entry("search.name", 2L), entry("search.name.empty", 2L),
            entry("search.text", 1L), entry("search.text.empty", 1L),
            entry("search.browse", 1L), entry("search.browse.empty", 1L),
        )
        val terms = jdbc.query("SELECT mode, term, count FROM usage_zero_results WHERE week = ?", { rs, _ ->
            Triple(rs.getString(1), rs.getString(2), rs.getLong(3))
        }, Date.valueOf(counter.weekOf(counter.today())))
        assertThat(terms).containsExactlyInAnyOrder(Triple("name", "qwxzyvv axqz", 1L), Triple("text", "zzqqxx", 1L))
    }

    @Test
    fun `counts autocomplete requests and unknown cards are not views`() {
        assertThat(mvc.get().uri("/api/cards/autocomplete?q=qwxzyvv")).hasStatusOk()
        assertThat(mvc.get().uri("/api/cards/does-not-exist")).hasStatus(HttpStatus.NOT_FOUND)
        counter.flush()

        assertThat(daily()).contains(entry("autocomplete", 1L), entry("autocomplete.empty", 1L)).doesNotContainKey("detail.views")
    }

    @Test
    fun `stores nothing that identifies a person`() {
        val columns = jdbc.queryForList(
            "SELECT column_name FROM information_schema.columns WHERE table_schema = 'public' AND table_name LIKE 'usage\\_%'", String::class.java,
        )
        assertThat(columns).containsOnly("day", "metric", "value", "name", "props", "count", "week", "card_id", "mode", "term")
    }

    private fun daily(): Map<String, Long> =
        jdbc.query("SELECT metric, value FROM usage_daily WHERE day = ?", { rs, _ -> rs.getString(1) to rs.getLong(2) },
            Date.valueOf(counter.today())).toMap()

    private fun post(body: String, type: MediaType = MediaType.APPLICATION_JSON, ip: String = this.ip) =
        mvc.post().uri("/api/usage").contentType(type).content(body).with { it.remoteAddr = ip; it }

    private companion object {
        val NEXT_IP = AtomicInteger()
    }
}
