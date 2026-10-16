package com.victor.mtgcardsearch.card.service

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.card.domain.CardDetail
import com.victor.mtgcardsearch.card.domain.CardFace
import com.victor.mtgcardsearch.card.repository.CachedCardRepository
import com.victor.mtgcardsearch.card.repository.CardTranslationRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Card detail: the representative printing, all faces, the legality table and the official translations.
 * Reads only the local catalog.
 */
@Service
@Transactional(readOnly = true)
class CardDetailService(
    private val cardRepository: CachedCardRepository,
    private val translationRepository: CardTranslationRepository,
) {

    /**
     * The card with Scryfall ID [id], or null. Also accepts an oracle ID, so links keep working after
     * Scryfall picks a new representative printing (which changes the card's id).
     */
    fun getCardDetail(id: String): CardDetail? =
        (cardRepository.findByIdOrNull(id) ?: cardRepository.findByOracleId(id))?.toDetail()

    private fun CachedCard.toDetail() = CardDetail(
        id = id,
        oracleId = oracleId,
        name = name,
        layout = layout,
        manaCost = manaCost,
        cmc = cmc,
        typeLine = typeLine,
        oracleText = oracleText,
        power = power,
        toughness = toughness,
        loyalty = loyalty,
        defense = defense,
        colors = colors,
        colorIndicator = colorIndicator,
        colorIdentity = colorIdentity,
        rarity = rarity,
        setCode = setCode,
        releasedAt = releasedAt,
        imageUrl = imageUrl,
        artist = artist,
        priceUsd = priceUsd,
        updatedAt = updatedAt,
        legalities = inScryfallOrder(legalities),
        faces = faces.map { it.toDetail() }, // @OrderBy faceIndex
        translations = translationRepository.findByOracleId(oracleId),
    )

    private fun CardFace.toDetail() = CardDetail.Face(
        index = faceIndex,
        name = name,
        manaCost = manaCost,
        typeLine = typeLine,
        oracleText = oracleText,
        power = power,
        toughness = toughness,
        loyalty = loyalty,
        defense = defense,
        colors = colors,
        colorIndicator = colorIndicator,
        imageUrl = imageUrl,
    )

    companion object {
        /**
         * Scryfall's own format order (as in the bulk file). JSONB does not keep key order, so it is
         * restored here; formats Scryfall adds later go at the end, alphabetically.
         */
        val FORMAT_ORDER = listOf(
            "standard", "future", "historic", "timeless", "gladiator", "pioneer", "modern", "legacy", "pauper",
            "vintage", "penny", "commander", "oathbreaker", "standardbrawl", "brawl", "competitivebrawl", "alchemy",
            "paupercommander", "duel", "oldschool", "premodern", "predh",
        )

        internal fun inScryfallOrder(legalities: Map<String, String>): Map<String, String> =
            legalities.entries
                .sortedWith(compareBy({ FORMAT_ORDER.indexOf(it.key).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { it.key }))
                .associateTo(LinkedHashMap()) { it.key to it.value }
    }
}
