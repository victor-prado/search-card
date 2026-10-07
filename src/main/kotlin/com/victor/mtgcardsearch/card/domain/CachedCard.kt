package com.victor.mtgcardsearch.card.domain

import jakarta.persistence.CascadeType
import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.OneToMany
import jakarta.persistence.OrderBy
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime

/**
 * One row per unique card, from Scryfall's Oracle Cards bulk file (PRD §4).
 * Image, price, set and artist belong to the representative printing Scryfall picked.
 */
@Entity
@Table(name = "cached_cards")
class CachedCard(
    /** Scryfall ID of the representative printing. */
    @Id
    var id: String,

    @Column(nullable = false, unique = true)
    var oracleId: String,

    @Column(nullable = false)
    var name: String,

    /** normal, transform, modal_dfc, split, adventure, meld… */
    @Column(nullable = false)
    var layout: String = "normal",

    var manaCost: String? = null,

    @Column(precision = 10, scale = 2)
    var cmc: BigDecimal? = null,

    var typeLine: String? = null,

    var power: String? = null,

    var toughness: String? = null,

    var loyalty: String? = null,

    /** Battles. */
    var defense: String? = null,

    /** For multi-face cards, the faces' text concatenated by the sync, so search finds them (arquitetura §4.4). */
    @Column(columnDefinition = "text")
    var oracleText: String? = null,

    /** Scryfall color letters, e.g. ["W", "U"]. Null when Scryfall only gives colors per face. */
    @JdbcTypeCode(SqlTypes.JSON)
    var colors: List<String>? = null,

    /** Color of a card with no mana cost that still has a color (e.g. Dryad Arbor). */
    @JdbcTypeCode(SqlTypes.JSON)
    var colorIndicator: List<String>? = null,

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    var colorIdentity: List<String> = emptyList(),

    var rarity: String? = null,

    var setCode: String? = null,

    var releasedAt: LocalDate? = null,

    @Column(columnDefinition = "text")
    var imageUrl: String? = null,

    /** Must stay visible next to the image in the UI (PRD §8). */
    var artist: String? = null,

    /** Estimate only, never a transaction price (PRD §8). */
    @Column(precision = 10, scale = 2)
    var priceUsd: BigDecimal? = null,

    /** Raw per-format legality object from Scryfall, e.g. {"commander": "legal"}. */
    @JdbcTypeCode(SqlTypes.JSON)
    @Column(nullable = false)
    var legalities: Map<String, String> = emptyMap(),

    var updatedAt: OffsetDateTime? = null,
) {
    /** Secondary faces of DFC / split / adventure cards; empty for single-faced cards. */
    @OneToMany(mappedBy = "card", cascade = [CascadeType.ALL], orphanRemoval = true)
    @OrderBy("faceIndex")
    val faces: MutableList<CardFace> = mutableListOf()

    fun addFace(face: CardFace) {
        face.card = this
        faces.add(face)
    }

    override fun equals(other: Any?): Boolean = this === other || (other is CachedCard && id == other.id)

    override fun hashCode(): Int = id.hashCode()

    override fun toString(): String = "CachedCard(id=$id, name=$name)"
}
