package com.victor.mtgcardsearch.usage.service

import com.victor.mtgcardsearch.card.domain.CardSuggestion
import com.victor.mtgcardsearch.card.domain.SearchCriteria
import com.victor.mtgcardsearch.common.SlidingWindowRateLimiter
import com.victor.mtgcardsearch.common.api.TooManyRequestsException
import com.victor.mtgcardsearch.usage.UsageEvents
import org.springframework.stereotype.Service
import java.text.Normalizer
import java.time.Clock

/**
 * What the app counts (proposals 003 and 008), as totals only: the server side of the searches and
 * card views, and what browsers report in POST /api/usage. Nothing that identifies a person is kept.
 */
@Service
class UsageRecorder(
    private val properties: UsageProperties,
    private val counter: UsageCounter,
    clock: Clock,
) {
    private val rateLimiter = SlidingWindowRateLimiter(
        properties.rateLimit.max, properties.rateLimit.window, clock, "usage.rate-limit",
    )

    /**
     * A search (only its first page: the next pages are the same search). By mode — name, card text, or
     * just filters — and whether it found nothing; for an empty search without filters, also its terms.
     * A request for a single card ([size] 1) is the live count of the phone's filter sheet, not a search.
     */
    fun searched(criteria: SearchCriteria, rawQuery: String?, rawText: String?, page: Int, size: Int, total: Long) {
        if (page != 0 || size == 1) return
        val mode = when {
            criteria.name != null -> "name"
            criteria.textTerms.isNotEmpty() -> "text"
            else -> "browse"
        }
        counter.metric("search.$mode")
        if (total > 0) return
        counter.metric("search.$mode.empty")
        val term = normalize(if (mode == "name") rawQuery else rawText)
        if (mode != "browse" && term.isNotEmpty() && !criteria.hasFilters()) counter.zeroResult(mode, term)
    }

    /** Suggestions while typing: how many requests, how many came back empty, how many matched in Portuguese. */
    fun autocompleted(suggestions: List<CardSuggestion>) {
        counter.metric("autocomplete")
        when {
            suggestions.isEmpty() -> counter.metric("autocomplete.empty")
            suggestions.first().matchedLang == "pt" -> counter.metric("autocomplete.matched_pt")
        }
    }

    fun viewedCard(cardId: String) {
        counter.metric("detail.views")
        counter.cardView(cardId)
    }

    /**
     * What a browser reports: its daily visit (three yes/no answers it works out from the dates of its own
     * visits, which never leave it) and behaviour events from [UsageEvents]; anything off the list is
     * dropped. Rate-limited per client IP, which is not kept.
     * @throws IllegalArgumentException with more than [MAX_EVENTS] events (→ 400)
     * @throws TooManyRequestsException when [clientIp] sent too many in the window (→ 429)
     */
    fun reported(report: UsageReport, clientIp: String) {
        if (!properties.enabled) return
        val events = report.events.orEmpty()
        require(events.size <= MAX_EVENTS) { "events must have at most $MAX_EVENTS items" }
        rateLimiter.tryAcquire(clientIp)?.let { throw TooManyRequestsException(it) }

        report.visit?.let { visit ->
            counter.metric("visit.daily")
            if (visit.firstThisWeek) counter.metric("visit.week_first")
            if (visit.firstThisWeek && visit.visitedLastWeek) counter.metric("visit.week_returning")
            if (visit.firstEver) counter.metric("visit.first_ever")
        }
        for (event in events) {
            val props = UsageEvents.canonicalProps(event.name, event.props.orEmpty()) ?: continue
            counter.event(event.name, props)
        }
    }

    private fun SearchCriteria.hasFilters(): Boolean =
        colors != null || colorIdentity != null || typeTerms.isNotEmpty() || cmcMin != null || cmcMax != null ||
            rarities.isNotEmpty() || legality != null

    companion object {
        const val MAX_EVENTS = 50
        const val MAX_TERM = 100
        private val ACCENTS = Regex("\\p{M}+")
        private val WHITESPACE = Regex("\\s+")

        /** Lower case, no accents, single spaces, at most [MAX_TERM] characters. */
        fun normalize(term: String?): String =
            Normalizer.normalize(term.orEmpty(), Normalizer.Form.NFD).replace(ACCENTS, "")
                .lowercase().replace(WHITESPACE, " ").trim().take(MAX_TERM).trim()
    }
}

/** The body of POST /api/usage; both parts are optional. */
data class UsageReport(val visit: Visit? = null, val events: List<UsageEvent>? = null)

/** Worked out by the browser from the dates of its own visits. */
data class Visit(
    val firstThisWeek: Boolean = false,
    val visitedLastWeek: Boolean = false,
    val firstEver: Boolean = false,
)

data class UsageEvent(val name: String = "", val props: Map<String, String>? = null)
