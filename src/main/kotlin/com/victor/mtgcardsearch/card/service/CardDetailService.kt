package com.victor.mtgcardsearch.card.service

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.card.domain.CardDetail
import com.victor.mtgcardsearch.card.domain.CardFace
import com.victor.mtgcardsearch.card.domain.CardPrinting
import com.victor.mtgcardsearch.card.repository.CachedCardRepository
import com.victor.mtgcardsearch.card.repository.CardPrintingRepository
import com.victor.mtgcardsearch.card.repository.CardRulingRepository
import com.victor.mtgcardsearch.card.repository.CardTranslationRepository
import com.victor.mtgcardsearch.price.domain.ExchangeRate
import com.victor.mtgcardsearch.price.repository.ExchangeRateRepository
import org.springframework.data.repository.findByIdOrNull
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Card detail: the representative printing, all faces, the legality table, the official translations and
 * the Wizards rulings; and, apart, every paper printing of the card (proposal 015).
 * Reads only the local catalog.
 */
@Service
@Transactional(readOnly = true)
class CardDetailService(
    private val cardRepository: CachedCardRepository,
    private val translationRepository: CardTranslationRepository,
    private val rulingRepository: CardRulingRepository,
    private val printingRepository: CardPrintingRepository,
    private val exchangeRateRepository: ExchangeRateRepository,
) {

    /**
     * The card with Scryfall ID [id], or null. Also accepts an oracle ID, so links keep working after
     * Scryfall picks a new representative printing (which changes the card's id).
     */
    fun getCardDetail(id: String): CardDetail? = find(id)?.toDetail(exchangeRateRepository.latest())

    /**
     * Every paper printing of the card with Scryfall ID (or oracle ID) [id], newest first, or null when the card
     * does not exist. Empty for online-only cards, and before the first printings sync.
     */
    fun getPrintings(id: String): List<CardPrinting>? =
        find(id)?.let { printingRepository.findByOracleId(it.oracleId, it.id) }

    private fun find(id: String) = cardRepository.findByIdOrNull(id) ?: cardRepository.findByOracleId(id)

    private fun CachedCard.toDetail(rate: ExchangeRate?) = printingRepository.summary(oracleId, id).let { printings -> CardDetail(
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
        setName = printings.representativeSetName,
        releasedAt = releasedAt,
        imageUrl = imageUrl,
        artist = artist,
        priceUsd = priceUsd,
        priceBrl = rate?.toBrl(priceUsd),
        exchangeRate = rate,
        updatedAt = updatedAt,
        legalities = inPopularityOrder(legalities),
        faces = faces.map { it.toDetail() }, // @OrderBy faceIndex
        translations = translationRepository.findByOracleId(oracleId),
        rulings = rulingRepository.findByOracleId(oracleId),
        printingsCount = printings.printings,
    ) }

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
         * Formats by popularity in Brazil, Commander first: the table is read top to bottom, and the
         * format most players look for should not be buried (Scryfall's own order starts with Standard,
         * Future, Historic…). There is no public per-country data; this is a product call — paper
         * formats ahead of the Arena-only ones. JSONB does not keep key order anyway; formats Scryfall
         * adds later go at the end, alphabetically.
         */
        val FORMAT_ORDER = listOf(
            "commander", "pauper", "standard", "modern", "pioneer", "legacy", "paupercommander", "premodern",
            "vintage", "brawl", "standardbrawl", "historic", "timeless", "alchemy", "duel", "oathbreaker", "predh",
            "gladiator", "oldschool", "penny", "competitivebrawl", "future",
        )

        internal fun inPopularityOrder(legalities: Map<String, String>): Map<String, String> =
            legalities.entries
                .sortedWith(compareBy({ FORMAT_ORDER.indexOf(it.key).let { i -> if (i < 0) Int.MAX_VALUE else i } }, { it.key }))
                .associateTo(LinkedHashMap()) { it.key to it.value }
    }
}
