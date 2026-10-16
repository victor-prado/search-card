package com.victor.mtgcardsearch.common

/** Escapes LIKE / ILIKE wildcards so user input matches literally (Postgres' default escape is `\`). */
fun escapeLike(value: String): String =
    value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

/** SQL fragments for fuzzy name search over cached_cards.name (pg_trgm, idx_cards_name_trgm). */
object NameMatch {
    /** Word similarity (`<%`, default threshold 0.6): matches a word inside a longer name, tolerating typos. */
    const val WHERE = ":query <% name"

    /**
     * Ranking tuned on the real catalog: exact name, then exact face name ("stomp" → "Bonecrusher
     * Giant // Stomp"), then a name or face starting with the query, then the best face similarity,
     * then whole-name similarity, then word similarity. (Word similarity alone put "Lotus Bloom" above
     * "Black Lotus" for "blak lotus"; whole-name similarity alone put "Deadly Insect" above "Delver of
     * Secrets // Insectile Aberration" for "insectile".) Faces are the parts of the name split on " // ".
     */
    const val ORDER_BY = """
        lower(name) = lower(:query) DESC,
        lower(:query) = ANY(string_to_array(lower(name), ' // ')) DESC,
        EXISTS (SELECT 1 FROM unnest(lower(name) || string_to_array(lower(name), ' // ')) AS part
                WHERE starts_with(part, lower(:query))) DESC,
        (SELECT max(similarity(:query, part)) FROM unnest(string_to_array(name, ' // ')) AS part) DESC,
        similarity(:query, name) DESC,
        word_similarity(:query, name) DESC,
        name"""
}

/**
 * Name search over the English name and the official Portuguese one (PRD §3.5). The query has
 * `cached_cards c` and [JOIN], so `t.printed_name` is the card's Portuguese name, or null without one.
 * Portuguese is compared lowercased and without accents ("contramagica" → "Contramágica"), like
 * idx_card_translations_name_trgm; English keeps [NameMatch]'s comparisons and index.
 */
object BilingualNameMatch {
    const val JOIN = "LEFT JOIN card_translations t ON t.oracle_id = c.oracle_id AND t.lang = 'pt'"

    private const val PT_NAME = "f_unaccent(lower(t.printed_name))"
    private const val PT_QUERY = "f_unaccent(lower(:query))"

    /**
     * Cards whose English or Portuguese name word-matches `:query`. A UNION of ids instead of an OR, so
     * each side uses its own trigram index.
     */
    const val WHERE = """c.id IN (
        SELECT id FROM cached_cards WHERE :query <% name
        UNION
        SELECT ct.id FROM card_translations tt JOIN cached_cards ct ON ct.oracle_id = tt.oracle_id
        WHERE tt.lang = 'pt' AND $PT_QUERY <% f_unaccent(lower(tt.printed_name)))"""

    /** Cards whose English or Portuguese name starts with `:pattern` (a LIKE pattern ending in `%`). */
    const val WHERE_PREFIX = """c.id IN (
        SELECT id FROM cached_cards WHERE name ILIKE :pattern
        UNION
        SELECT ct.id FROM card_translations tt JOIN cached_cards ct ON ct.oracle_id = tt.oracle_id
        WHERE tt.lang = 'pt' AND f_unaccent(lower(tt.printed_name)) LIKE f_unaccent(lower(:pattern)))"""

    /** Whether the Portuguese name, not the English one, starts with `:pattern`. */
    const val PREFIX_IS_PT = "(c.name NOT ILIKE :pattern)"

    /** Whether the Portuguese name is the closer match for `:query`. */
    const val FUZZY_IS_PT = "(coalesce(word_similarity($PT_QUERY, $PT_NAME), 0) > word_similarity(:query, c.name))"

    /**
     * [NameMatch.ORDER_BY]'s keys, each taking the better of the two names: "raio" puts Lightning Bolt
     * (Raio) first, "pisar" puts Bonecrusher Giant // Stomp (Gigante Esmaga-ossos // Pisar) first. Booleans
     * are coalesced because a card without a translation gives NULL, which DESC would sort first.
     */
    val ORDER_BY = listOf(
        either("lower(c.name) = lower(:query)", "$PT_NAME = $PT_QUERY"),
        either("lower(:query) = ANY(string_to_array(lower(c.name), ' // '))", "$PT_QUERY = ANY(string_to_array($PT_NAME, ' // '))"),
        either(startsWith("lower(c.name)", "lower(:query)"), startsWith(PT_NAME, PT_QUERY)),
        "GREATEST(${bestFace("c.name", ":query")}, ${bestFace(PT_NAME, PT_QUERY)}) DESC",
        "GREATEST(similarity(:query, c.name), similarity($PT_QUERY, $PT_NAME)) DESC",
        "GREATEST(word_similarity(:query, c.name), word_similarity($PT_QUERY, $PT_NAME)) DESC",
        "c.name",
    ).joinToString(",\n")

    /**
     * Cards whose English Oracle text has every one of `count` terms (`:text0`, `:text1`… — LIKE patterns),
     * or whose Portuguese printed text has all of them, without accents (PRD §3.5). Each language matches
     * on its own: "damage dano" finds nothing. A UNION of ids, like [WHERE], so each side uses its trigram
     * index (idx_cards_oracle_text_trgm, idx_card_translations_text_trgm).
     */
    fun textWhere(count: Int): String {
        val english = (0 until count).joinToString(" AND ") { "oracle_text ILIKE :text$it" }
        val portuguese = (0 until count).joinToString(" AND ") { "f_unaccent(lower(tt.printed_text)) LIKE f_unaccent(lower(:text$it))" }
        return """c.id IN (
        SELECT id FROM cached_cards WHERE $english
        UNION
        SELECT ct.id FROM card_translations tt JOIN cached_cards ct ON ct.oracle_id = tt.oracle_id
        WHERE tt.lang = 'pt' AND $portuguese)"""
    }

    private fun either(english: String, portuguese: String) = "($english OR coalesce($portuguese, false)) DESC"

    private fun startsWith(name: String, query: String) =
        "EXISTS (SELECT 1 FROM unnest($name || string_to_array($name, ' // ')) AS part WHERE starts_with(part, $query))"

    private fun bestFace(name: String, query: String) =
        "(SELECT max(similarity($query, part)) FROM unnest(string_to_array($name, ' // ')) AS part)"
}
