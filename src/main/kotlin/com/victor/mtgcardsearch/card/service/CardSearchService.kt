package com.victor.mtgcardsearch.card.service

import com.victor.mtgcardsearch.card.domain.CardSummary
import com.victor.mtgcardsearch.card.domain.SearchCriteria
import com.victor.mtgcardsearch.card.repository.CachedCardRepository
import com.victor.mtgcardsearch.card.repository.CardNameView
import com.victor.mtgcardsearch.card.repository.CardSearchRepository
import org.springframework.data.domain.Page
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/** Card search and autocomplete. Reads only the local catalog — never calls Scryfall. */
@Service
@Transactional(readOnly = true)
class CardSearchService(
    private val searchRepository: CardSearchRepository,
    private val cardRepository: CachedCardRepository,
) {
    /**
     * Paged search with any combination of filters (see [SearchCriteria.of]).
     * @param page zero-based; @param size 1..[MAX_PAGE_SIZE].
     */
    fun search(criteria: SearchCriteria, page: Int = 0, size: Int = DEFAULT_PAGE_SIZE): Page<CardSummary> {
        require(page >= 0) { "page must be 0 or greater" }
        require(size in 1..MAX_PAGE_SIZE) { "size must be between 1 and $MAX_PAGE_SIZE" }
        return searchRepository.search(criteria, PageRequest.of(page, size))
    }

    /**
     * Up to [limit] suggestions for a partially typed name: names starting with [query] first
     * (alphabetical), then fuzzy matches ("bolt" → "Lightning Bolt", typos). Blank query → empty.
     */
    fun autocomplete(query: String, limit: Int = AUTOCOMPLETE_LIMIT): List<CardNameView> {
        val q = query.trim()
        if (q.isEmpty()) return emptyList()
        require(limit in 1..MAX_AUTOCOMPLETE_LIMIT) { "limit must be between 1 and $MAX_AUTOCOMPLETE_LIMIT" }

        val byPrefix = cardRepository.findByNamePrefix(q, limit)
        if (byPrefix.size >= limit) return byPrefix
        val seen = byPrefix.mapTo(HashSet()) { it.id }
        val fuzzy = cardRepository.findNamesByFuzzy(q, limit).filter { it.id !in seen }
        return (byPrefix + fuzzy).take(limit)
    }

    companion object {
        const val DEFAULT_PAGE_SIZE = 20
        const val MAX_PAGE_SIZE = 100
        const val AUTOCOMPLETE_LIMIT = 10
        const val MAX_AUTOCOMPLETE_LIMIT = 25
    }
}
