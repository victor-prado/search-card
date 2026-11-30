package com.victor.mtgcardsearch.sync.service

/**
 * Names one printing across languages: "set:number" (e.g. "isd:51"). A Portuguese printing has the set and
 * collector number of the English one (38,890 of 38,896 in the 2026-11-30 All Cards), so card_translations
 * stores these keys and card_printings matches them by `set_code || ':' || collector_number` (proposal 015).
 */
object PrintingKey {
    fun of(set: String, collectorNumber: String) = "$set:$collectorNumber"

    /** The same key in SQL, over card_printings columns. */
    const val SQL = "(set_code || ':' || collector_number)"
}
