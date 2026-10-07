package com.victor.mtgcardsearch.common

/** Escapes LIKE / ILIKE wildcards so user input matches literally (Postgres' default escape is `\`). */
fun escapeLike(value: String): String =
    value.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_")

/** SQL fragments for fuzzy name search over cached_cards.name (pg_trgm, idx_cards_name_trgm). */
object NameMatch {
    /** Word similarity (`<%`, default threshold 0.6): matches a word inside a longer name, tolerating typos. */
    const val WHERE = ":query <% name"

    /**
     * Ranking tuned on the real catalog: exact name, then names starting with the query, then
     * whole-name similarity, then word similarity. (Word similarity alone put "Lotus Bloom" above
     * "Black Lotus" for "blak lotus".)
     */
    const val ORDER_BY = """
        lower(name) = lower(:query) DESC,
        starts_with(lower(name), lower(:query)) DESC,
        similarity(:query, name) DESC,
        word_similarity(:query, name) DESC,
        name"""
}
