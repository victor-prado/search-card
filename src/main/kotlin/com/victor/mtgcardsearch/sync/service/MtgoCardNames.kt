package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.NamedCard

/**
 * Matches the card names of the Magic Online decklists to the catalog (proposta 016, tarefa 120): by the whole
 * name (927 of 960 names in a sample), by the front face of a card with faces (30: the MTGO writes only
 * `Delver of Secrets`), by the halves of a split card written with `/` (`Wear/Tear`) and, for the rest, by asking
 * Scryfall once per name per sync — that is how the MTGO's "Universes Within" names (`Darval, Whose Web
 * Protects` for Spider-Man, Web-Slinger) are found. A name nothing matches is left out of its deck.
 */
class MtgoCardNames(catalog: Map<String, String>, private val lookup: (String) -> NamedCard?) {
    private val byName = HashMap<String, String>()
    private val byFront = HashMap<String, String>()
    private val catalogIds = catalog.values.toHashSet()
    private val asked = HashMap<String, String?>()

    init {
        catalog.forEach { (name, oracleId) ->
            byName[key(name)] = oracleId
            if (" // " in name) byFront.putIfAbsent(key(name.substringBefore(" // ")), oracleId)
        }
    }

    /** The oracle_id of the catalog card the MTGO calls [name], or null when no catalog card matches. */
    fun oracleId(name: String): String? {
        val k = key(name)
        return byName[k]
            ?: byFront[k]
            ?: byName[key(name.replace(SPLIT, " // "))]
            ?: asked.getOrPut(k) { askScryfall(name) }
    }

    private fun askScryfall(name: String): String? {
        val card = lookup(name) ?: return null
        // A fuzzy search always finds something close: only an exact name, Oracle or printed, counts
        val same = key(card.name) == key(name) || card.printedName?.let(::key) == key(name)
        return card.oracleId?.takeIf { same && it in catalogIds }
    }

    private companion object {
        val SPLIT = Regex("""\s*/\s*""")

        fun key(name: String) = name.trim().lowercase()
    }
}
