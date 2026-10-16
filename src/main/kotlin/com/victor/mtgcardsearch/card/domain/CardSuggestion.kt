package com.victor.mtgcardsearch.card.domain

/** One autocomplete suggestion; type line and mana cost help tell similar names apart. */
data class CardSuggestion(
    val id: String,
    val name: String,
    val typeLine: String?,
    val manaCost: String?,
    /** Official Portuguese name (PRD §3.5), or null when the card was never printed in Portuguese. */
    val printedName: String?,
    /** Which name matched what was typed — "en" ([name]) or "pt" ([printedName]) — so the UI can show that one first. */
    val matchedLang: String,
)
