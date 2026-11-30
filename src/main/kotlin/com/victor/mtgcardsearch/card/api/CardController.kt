package com.victor.mtgcardsearch.card.api

import com.victor.mtgcardsearch.card.domain.CardDetail
import com.victor.mtgcardsearch.card.domain.CardPrinting
import com.victor.mtgcardsearch.card.domain.CardSuggestion
import com.victor.mtgcardsearch.card.domain.CardSummary
import com.victor.mtgcardsearch.card.domain.SearchCriteria
import com.victor.mtgcardsearch.card.service.CardDetailService
import com.victor.mtgcardsearch.card.service.CardSearchService
import com.victor.mtgcardsearch.common.api.NotFoundException
import com.victor.mtgcardsearch.common.api.PageResponse
import com.victor.mtgcardsearch.usage.service.UsageRecorder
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
    private val usage: UsageRecorder,
) {
    /** Name suggestions while typing, in English or Portuguese; the frontend debounces. */
    @GetMapping("/autocomplete")
    fun autocomplete(
        @RequestParam q: String,
        @RequestParam(defaultValue = "${CardSearchService.AUTOCOMPLETE_LIMIT}") limit: Int,
    ): List<CardSuggestion> = searchService.autocomplete(q, limit).also(usage::autocompleted)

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
        val result = searchService.search(criteria, page, size)
        usage.searched(criteria, q, text, page, size, result.totalElements)
        return PageResponse.from(result)
    }

    /** Card detail by Scryfall ID (or oracle ID); 404 if unknown. */
    @GetMapping("/{id}")
    fun detail(@PathVariable id: String): CardDetail {
        val card = detailService.getCardDetail(id) ?: throw NotFoundException("Card '$id' not found")
        usage.viewedCard(card.id)
        return card
    }

    /**
     * Every paper printing of the card, newest first (proposal 015); 404 if the card is unknown, empty for
     * online-only cards. Only the "Impressão" combobox asks for it, when opened: not counted as a card view.
     */
    @GetMapping("/{id}/printings")
    fun printings(@PathVariable id: String): List<CardPrinting> =
        detailService.getPrintings(id) ?: throw NotFoundException("Card '$id' not found")
}
