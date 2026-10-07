package com.victor.mtgcardsearch.price.domain

import com.victor.mtgcardsearch.card.domain.CachedCard
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.math.BigDecimal
import java.time.LocalDate

/**
 * Daily price snapshot of a card's representative printing, for the trend line (PRD §3.2).
 * One row per card per day — UNIQUE (card_id, captured_at).
 */
@Entity
@Table(name = "price_history")
class PriceHistory(
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "card_id")
    var card: CachedCard,

    @Column(nullable = false)
    var capturedAt: LocalDate,

    /** Estimate only (PRD §8); null when Scryfall had no USD price that day. */
    @Column(precision = 10, scale = 2)
    var priceUsd: BigDecimal? = null,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    override fun toString(): String = "PriceHistory(id=$id, capturedAt=$capturedAt, priceUsd=$priceUsd)"
}
