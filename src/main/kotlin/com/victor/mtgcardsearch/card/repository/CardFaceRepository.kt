package com.victor.mtgcardsearch.card.repository

import com.victor.mtgcardsearch.card.domain.CardFace
import org.springframework.data.jpa.repository.JpaRepository
import java.util.UUID

interface CardFaceRepository : JpaRepository<CardFace, UUID> {

    fun findByCardIdOrderByFaceIndex(cardId: String): List<CardFace>
}
