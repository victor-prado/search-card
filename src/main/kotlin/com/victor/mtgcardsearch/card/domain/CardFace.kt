package com.victor.mtgcardsearch.card.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.FetchType
import jakarta.persistence.GeneratedValue
import jakarta.persistence.Id
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import org.hibernate.annotations.JdbcTypeCode
import org.hibernate.type.SqlTypes
import java.util.UUID

/** One face of a DFC / split / adventure card (face_index 0 = front). */
@Entity
@Table(name = "card_faces")
class CardFace(
    @Column(nullable = false)
    var faceIndex: Int,

    @Column(nullable = false)
    var name: String,

    var manaCost: String? = null,

    var typeLine: String? = null,

    @Column(columnDefinition = "text")
    var oracleText: String? = null,

    var power: String? = null,

    var toughness: String? = null,

    var loyalty: String? = null,

    var defense: String? = null,

    /** Only sent by Scryfall for faces with their own image (transform / modal DFC). */
    @JdbcTypeCode(SqlTypes.JSON)
    var colors: List<String>? = null,

    /** e.g. the back of Delver of Secrets has no mana cost but is blue. */
    @JdbcTypeCode(SqlTypes.JSON)
    var colorIndicator: List<String>? = null,

    /** Only set for faces with their own image (transform / modal DFC). */
    @Column(columnDefinition = "text")
    var imageUrl: String? = null,
) {
    @Id
    @GeneratedValue
    var id: UUID? = null

    /** Set through [CachedCard.addFace]. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "card_id")
    var card: CachedCard? = null

    override fun toString(): String = "CardFace(id=$id, faceIndex=$faceIndex, name=$name)"
}
