package com.victor.mtgcardsearch.deck.api

import com.victor.mtgcardsearch.common.api.NotFoundException
import com.victor.mtgcardsearch.deck.domain.CardTournaments
import com.victor.mtgcardsearch.deck.domain.DeckDetail
import com.victor.mtgcardsearch.deck.service.DeckService
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/** The tournament decks (proposta 016), read-only and without authentication, from the local database only. */
@RestController
@RequestMapping("/api")
class DeckController(private val service: DeckService) {

    /**
     * How much the card is played in the last 4 weeks of tournaments, by format, and its newest decks; 404 if the
     * card is unknown. The card page asks for it after the detail loads: not counted as a card view.
     */
    @GetMapping("/cards/{id}/tournaments")
    fun cardTournaments(@PathVariable id: String): CardTournaments =
        service.cardTournaments(id) ?: throw NotFoundException("Card '$id' not found")

    /** A tournament deck with its cards and price; 404 if unknown (or older than the retention). */
    @GetMapping("/decks/{id}")
    fun deck(@PathVariable id: Long): DeckDetail = service.deck(id) ?: throw NotFoundException("Deck '$id' not found")
}
