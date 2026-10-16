package com.victor.mtgcardsearch.card.domain

import java.math.BigDecimal

/**
 * Card search filters (arquitetura §4.3). Every field is optional; null or empty means "no filter".
 * Build it with [SearchCriteria.of], which validates and normalizes raw request values.
 */
data class SearchCriteria(
    /** Fuzzy, typo-tolerant name. */
    val name: String? = null,
    /**
     * Card text: every term must appear, all in the English Oracle text or all in the Portuguese printed
     * text (PRD §3.5); "quoted phrases" stay together.
     */
    val textTerms: List<String> = emptyList(),
    val colors: ColorFilter? = null,
    val colorIdentity: ColorFilter? = null,
    /** Type line: every term must appear, e.g. ["legendary", "creature"]. */
    val typeTerms: List<String> = emptyList(),
    val cmcMin: BigDecimal? = null,
    val cmcMax: BigDecimal? = null,
    val rarities: Set<String> = emptySet(),
    val legality: LegalityFilter? = null,
    val sort: CardSort = if (name != null) CardSort.RELEVANCE else CardSort.NAME,
    val direction: SortDirection = SortDirection.ASC,
) {
    init {
        require(cmcMin == null || cmcMax == null || cmcMin <= cmcMax) { "cmcMin must not be greater than cmcMax" }
        require(sort != CardSort.RELEVANCE || name != null) { "sort=relevance needs a name query (q)" }
    }

    companion object {
        val COLORS = listOf("W", "U", "B", "R", "G")
        val RARITIES = setOf("common", "uncommon", "rare", "mythic", "special", "bonus")
        val LEGALITIES = setOf("legal", "not_legal", "restricted", "banned")
        private val FORMAT = Regex("[a-z0-9_]{1,30}")
        private val TERM = Regex("\"([^\"]+)\"|(\\S+)")

        /**
         * Validates raw request values (case-insensitive) and builds the criteria.
         * @throws IllegalArgumentException on an unknown color, rarity, format, legality, sort or direction.
         */
        fun of(
            q: String? = null,
            text: String? = null,
            colors: Collection<String>? = null,
            colorMatch: String? = null,
            identity: Collection<String>? = null,
            identityMatch: String? = null,
            type: String? = null,
            cmcMin: BigDecimal? = null,
            cmcMax: BigDecimal? = null,
            rarity: Collection<String>? = null,
            format: String? = null,
            legality: String? = null,
            sort: String? = null,
            dir: String? = null,
        ): SearchCriteria {
            val name = q?.trim()?.ifEmpty { null }
            return SearchCriteria(
                name = name,
                textTerms = terms(text),
                colors = ColorFilter.of(colors, colorMatch, default = ColorMatch.AT_LEAST),
                colorIdentity = ColorFilter.of(identity, identityMatch, default = ColorMatch.AT_MOST),
                typeTerms = terms(type),
                cmcMin = cmcMin,
                cmcMax = cmcMax,
                rarities = splitValues(rarity).map { it.lowercase() }
                    .onEach { require(it in RARITIES) { "Unknown rarity '$it'; use one of $RARITIES" } }
                    .toSet(),
                legality = format?.trim()?.lowercase()?.ifEmpty { null }?.let { f ->
                    require(FORMAT.matches(f)) { "Invalid format '$format'" }
                    val status = legality?.trim()?.lowercase()?.ifEmpty { null } ?: "legal"
                    require(status in LEGALITIES) { "Unknown legality '$legality'; use one of $LEGALITIES" }
                    LegalityFilter(f, status)
                },
                sort = sort?.trim()?.ifEmpty { null }?.let { enumValue<CardSort>(it, "sort") }
                    ?: if (name != null) CardSort.RELEVANCE else CardSort.NAME,
                direction = dir?.trim()?.ifEmpty { null }?.let { enumValue<SortDirection>(it, "dir") } ?: SortDirection.ASC,
            )
        }

        /** Splits free text into search terms; "quoted phrases" stay one term. */
        internal fun terms(text: String?): List<String> =
            if (text.isNullOrBlank()) emptyList()
            else TERM.findAll(text).map { (it.groups[1] ?: it.groups[2])!!.value.trim() }.filter { it.isNotEmpty() }.toList()

        /** Accepts repeated params (`colors=W&colors=U`) and comma lists (`colors=W,U`). */
        internal fun splitValues(values: Collection<String>?): List<String> =
            values.orEmpty().flatMap { it.split(',') }.map { it.trim() }.filter { it.isNotEmpty() }

        internal inline fun <reified E : Enum<E>> enumValue(value: String, param: String): E =
            enumValues<E>().find { it.name.equals(value.trim(), ignoreCase = true) }
                ?: throw IllegalArgumentException(
                    "Unknown $param '$value'; use one of ${enumValues<E>().map { it.name.lowercase() }}",
                )
    }
}

/**
 * Filter on a JSONB color array (`colors` or `color_identity`). "C" means colorless and cannot be
 * combined with colors.
 */
data class ColorFilter(val colors: Set<String>, val match: ColorMatch) {
    val colorless: Boolean get() = colors.isEmpty()

    companion object {
        internal fun of(values: Collection<String>?, match: String?, default: ColorMatch): ColorFilter? {
            val letters = SearchCriteria.splitValues(values).flatMap { v -> v.uppercase().map(Char::toString) }
            if (letters.isEmpty()) return null
            letters.forEach { require(it in SearchCriteria.COLORS || it == "C") { "Unknown color '$it'; use W, U, B, R, G or C" } }
            require("C" !in letters || letters.all { it == "C" }) { "Colorless (C) cannot be combined with colors" }
            val mode = match?.trim()?.ifEmpty { null }?.let { SearchCriteria.enumValue<ColorMatch>(it, "color match") } ?: default
            return ColorFilter(letters.filter { it != "C" }.sortedBy(SearchCriteria.COLORS::indexOf).toSet(), mode)
        }
    }
}

enum class ColorMatch {
    /** Exactly these colors. */
    EXACT,

    /** These colors, possibly more — Scryfall's `c:`. Default for colors. */
    AT_LEAST,

    /** Only colors among these (colorless included) — Scryfall's `id:`, what Commander deck building needs. Default for identity. */
    AT_MOST,
}

/** Scryfall per-format legality, e.g. commander = legal. */
data class LegalityFilter(val format: String, val status: String)

enum class CardSort { RELEVANCE, NAME, CMC, PRICE, RELEASED }

enum class SortDirection { ASC, DESC }
