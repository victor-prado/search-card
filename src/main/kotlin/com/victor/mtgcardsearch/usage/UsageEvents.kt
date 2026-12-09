package com.victor.mtgcardsearch.usage

/**
 * The closed list of behaviour events the browser may send (proposal 008), with each property and its
 * allowed values. Anything else is dropped. Mirrored in frontend/src/utils/usage-events.ts and listed
 * in docs/uso.md — keep the three in step.
 */
object UsageEvents {
    val ALLOWED: Map<String, Map<String, Set<String>>> = mapOf(
        // How a search ended, summed up by the browser: opened a card (and at which position), searched
        // again within 60 s without opening one, or left
        "search_outcome" to mapOf(
            "outcome" to setOf("clicked", "refined", "abandoned"),
            "position" to setOf("1", "2-5", "6-20", "next_page"),
            "mode" to setOf("name", "text", "browse"),
        ),
        // How a search started: a suggestion (and its position), Enter, or the pause while typing
        "search_entry" to mapOf(
            "via" to setOf("suggestion", "enter", "debounce"),
            "suggestion_position" to setOf("1", "2-3", "4-10"),
        ),
        // One per active filter of an applied search, and whether that search found anything
        "filter_used" to mapOf(
            "filter" to setOf("color", "color_scope", "type", "cmc", "rarity", "format", "sort"),
            "result" to setOf("some", "none"),
        ),
        // Once a day, with the visit
        "client" to mapOf(
            "device" to setOf("phone", "tablet", "desktop"),
            "display" to setOf("browser", "standalone"),
        ),
        "api_error" to mapOf(
            "endpoint" to setOf("search", "autocomplete", "detail", "printings", "tournaments", "deck", "feedback"),
            "kind" to setOf("network", "timeout", "4xx", "5xx"),
        ),
        // How long a search took, as the browser saw it
        "search_time" to mapOf("duration" to setOf("<0.5s", "0.5-2s", ">2s")),
        // The detail switched to Portuguese (proposal 002)
        "detail_lang_pt" to emptyMap(),
        // "Ver na LigaMagic" opened from the detail (proposal 009)
        "price_link" to emptyMap(),
        // "Ver mais N notas" opened in the detail's rulings (proposal 007)
        "rulings_more" to emptyMap(),
        // The advanced filters opened: "Filtros avançados" on the home page or "Busca avançada" on the
        // card detail (proposal 012). Without `from`, sent before it existed: the home page
        "advanced_filters_open" to mapOf("from" to setOf("home", "card")),
        // The "Impressão" combobox opened in the detail (proposal 015)
        "printings_open" to emptyMap(),
        // Another printing chosen in it: its position in the list as shown, the order used and whether only
        // the Portuguese ones were listed
        "printing_select" to mapOf(
            "position" to setOf("1", "2-5", "6-20", "21+"),
            "sort" to setOf("newest", "cheapest"),
            "pt_only" to setOf("true", "false"),
        ),
        // The "Em torneios" section showed in the detail (proposta 016), once per card, with the format the card is
        // most played in
        "tournament_section_view" to mapOf("format" to setOf("pauper", "modern", "commander")),
        // A tournament deck page opened: from the card detail's section, or straight (a link, a reload)
        "deck_open" to mapOf("from" to setOf("card", "direct")),
    )

    /**
     * The stored form of an event's properties — `key=value` pairs sorted by key, joined by `;` — or null
     * when the event, a property or a value is not on the list. Every property is optional.
     */
    fun canonicalProps(name: String, props: Map<String, String>): String? {
        val allowed = ALLOWED[name] ?: return null
        if (props.any { (key, value) -> allowed[key]?.contains(value) != true }) return null
        return props.toSortedMap().entries.joinToString(";") { (key, value) -> "$key=$value" }
    }
}
