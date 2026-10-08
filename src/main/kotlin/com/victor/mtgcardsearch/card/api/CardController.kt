package com.victor.mtgcardsearch.card.api

import com.victor.mtgcardsearch.card.domain.CardDetail
import com.victor.mtgcardsearch.card.domain.CardSummary
import com.victor.mtgcardsearch.card.domain.SearchCriteria
import com.victor.mtgcardsearch.card.service.CardDetailService
import com.victor.mtgcardsearch.card.service.CardSearchService
import com.victor.mtgcardsearch.common.api.NotFoundException
import com.victor.mtgcardsearch.common.api.PageResponse
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.math.BigDecimal

/** Read-only card API, no authentication (arquitetura §4.3). Never calls Scryfall — only the local catalog. */
@RestController
@RequestMapping("/api/cards")
class CardController(
    private val searchService: CardSearchService,
    private val detailService: CardDetailService,
) {
    /** Name suggestions while typing; the frontend debounces. */
    @GetMapping("/autocomplete")
    fun autocomplete(
        @RequestParam q: String,
        @RequestParam(defaultValue = "${CardSearchService.AUTOCOMPLETE_LIMIT}") limit: Int,
    ): List<CardSuggestion> =
        searchService.autocomplete(q, limit).map { CardSuggestion(it.id, it.name, it.typeLine, it.manaCost) }

    /**
     * Paged search; every filter is optional. Multi-value filters accept repeated params or comma lists
     * (`colors=U&colors=R` or `colors=U,R`). See [SearchCriteria.of] for values and defaults.
     */
    @GetMapping("/search")
    fun search(
        @RequestParam(required = false) q: String?,
        @RequestParam(required = false) text: String?,
        @RequestParam(required = false) colors: List<String>?,
        @RequestParam(required = false) colorMatch: String?,
        @RequestParam(required = false) identity: List<String>?,
        @RequestParam(required = false) identityMatch: String?,
        @RequestParam(required = false) type: String?,
        @RequestParam(required = false) cmcMin: BigDecimal?,
        @RequestParam(required = false) cmcMax: BigDecimal?,
        @RequestParam(required = false) rarity: List<String>?,
        @RequestParam(required = false) format: String?,
        @RequestParam(required = false) legality: String?,
        @RequestParam(required = false) sort: String?,
        @RequestParam(required = false) dir: String?,
        @RequestParam(defaultValue = "0") page: Int,
        @RequestParam(defaultValue = "${CardSearchService.DEFAULT_PAGE_SIZE}") size: Int,
    ): PageResponse<CardSummary> {
        val criteria = SearchCriteria.of(
            q = q, text = text, colors = colors, colorMatch = colorMatch, identity = identity,
            identityMatch = identityMatch, type = type, cmcMin = cmcMin, cmcMax = cmcMax, rarity = rarity,
            format = format, legality = legality, sort = sort, dir = dir,
        )
        return PageResponse.from(searchService.search(criteria, page, size))
    }

    /** Card detail by Scryfall ID (or oracle ID); 404 if unknown. */
    @GetMapping("/{id}")
    fun detail(@PathVariable id: String): CardDetail =
        detailService.getCardDetail(id) ?: throw NotFoundException("Card '$id' not found")
}

/** One autocomplete suggestion; type line and mana cost help tell similar names apart. */
data class CardSuggestion(val id: String, val name: String, val typeLine: String?, val manaCost: String?)
