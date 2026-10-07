package com.victor.mtgcardsearch.price.api

import com.victor.mtgcardsearch.price.domain.PricePoint
import com.victor.mtgcardsearch.price.service.PriceHistoryService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
class PriceController(private val priceService: PriceHistoryService) {

    /** Price trend of the card's representative printing over the last [days] days; 404 if the card is unknown. */
    @GetMapping("/api/cards/{id}/prices")
    fun prices(
        @PathVariable id: String,
        @RequestParam(defaultValue = "${PriceHistoryService.DEFAULT_DAYS}") days: Int,
    ): ResponseEntity<List<PricePoint>> =
        priceService.getPriceTrend(id, days)?.let { ResponseEntity.ok(it) } ?: ResponseEntity.notFound().build()
}
