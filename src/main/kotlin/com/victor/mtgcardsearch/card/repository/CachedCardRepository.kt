package com.victor.mtgcardsearch.card.repository

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.common.NameMatch
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.NativeQuery

interface CachedCardRepository : JpaRepository<CachedCard, String>, JpaSpecificationExecutor<CachedCard> {

    /**
     * Typo-tolerant name search ("bolt" → "Lightning Bolt", "blak lotus" → "Black Lotus"), best matches
     * first (see [NameMatch]). The pageable's sort is ignored.
     */
    @NativeQuery(
        value = "SELECT * FROM cached_cards WHERE ${NameMatch.WHERE} ORDER BY ${NameMatch.ORDER_BY}",
        countQuery = "SELECT count(*) FROM cached_cards WHERE ${NameMatch.WHERE}",
    )
    fun findByNameFuzzy(query: String, pageable: Pageable): Page<CachedCard>

    fun findByOracleId(oracleId: String): CachedCard?
}
