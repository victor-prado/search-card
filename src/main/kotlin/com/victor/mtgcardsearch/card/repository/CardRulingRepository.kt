package com.victor.mtgcardsearch.card.repository

import com.victor.mtgcardsearch.card.domain.CardDetail
import org.springframework.jdbc.core.JdbcTemplate
import org.springframework.stereotype.Repository
import java.time.LocalDate

/** Reads card_rulings, which the rulings sync writes (arquitetura §4.5.3). */
@Repository
class CardRulingRepository(private val jdbc: JdbcTemplate) {

    /** The card's Wizards rulings, oldest first and, on the same day, in Scryfall's order; empty without any. */
    fun findByOracleId(oracleId: String): List<CardDetail.Ruling> =
        jdbc.query(
            "SELECT published_at, comment FROM card_rulings WHERE oracle_id = ? ORDER BY published_at, position",
            { rs, _ -> CardDetail.Ruling(rs.getObject("published_at", LocalDate::class.java), rs.getString("comment")) },
            oracleId,
        )
}
