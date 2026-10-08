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
