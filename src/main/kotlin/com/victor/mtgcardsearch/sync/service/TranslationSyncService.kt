package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallCard
import com.victor.mtgcardsearch.sync.client.ScryfallClient
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import org.springframework.transaction.support.TransactionTemplate
import tools.jackson.databind.json.JsonMapper
import java.io.InputStream
import java.time.Duration
import java.time.Instant

/**
 * The official Portuguese text of each card (PRD §3.5, arquitetura §4.5.1): streams Scryfall's All Cards bulk
 * file, keeps the best Portuguese printing of each catalog card and replaces card_translations with them,
 * along with the key of every printing the card had in Portuguese (the "em português" mark of proposal 015).
 *
 * Separate from [ScryfallSyncService]: it downloads ~400 MB, so it runs at most every
 * [TranslationSyncProperties.maxAge], outside the catalog's transaction, and a failure never touches the catalog.
 */
@Service
class TranslationSyncService(
    private val client: ScryfallClient,
    private val writer: TranslationWriter,
    private val runs: SyncRunRepository,
    private val transactions: TransactionTemplate,
    private val jsonMapper: JsonMapper,
    private val properties: TranslationSyncProperties,
) {
    private val log = LoggerFactory.getLogger(javaClass)

    /** @param force sync even if the last successful one is newer than [TranslationSyncProperties.maxAge]. */
    fun sync(force: Boolean = false): TranslationSyncResult {
        if (!properties.enabled) return TranslationSyncResult.Disabled
        val startedAt = Instant.now()
        val lastSuccess = runs.lastSuccessfulFinishedAt(SyncRunRepository.TRANSLATIONS)
        if (!force && lastSuccess != null && lastSuccess.isAfter(startedAt - properties.maxAge)) {
            log.info("Portuguese translations synced at {}; next sync after {}", lastSuccess, lastSuccess + properties.maxAge)
            return TranslationSyncResult.Fresh
        }
        val catalog = writer.catalogNames()
        if (catalog.isEmpty()) return TranslationSyncResult.EmptyCatalog

        val entry = client.getBulkDataEntry(ScryfallClient.ALL_CARDS)
        log.info("Syncing Portuguese translations from All Cards updated at {}", entry.updatedAt)
        try {
            val (translations, keys, portuguesePrintings) =
                client.downloadBulkFile(entry.downloadUri) { input -> pickTranslations(input, catalog) }
            val result = transactions.execute {
                if (!writer.tryLock()) return@execute TranslationSyncResult.AlreadyRunning
                writer.replace(LANG, translations, keys)
                runs.record(
                    startedAt, "SUCCESS", entry.updatedAt, translations.size, portuguesePrintings - translations.size,
                    kind = SyncRunRepository.TRANSLATIONS,
                )
                TranslationSyncResult.Completed(translations.size, portuguesePrintings, Duration.between(startedAt, Instant.now()))
            }
            log.info("Portuguese translations sync finished: {}", result)
            return result
        } catch (e: Exception) {
            log.error("Portuguese translations sync failed", e)
            runs.record(
                startedAt, "FAILED", entry.updatedAt, error = e.toString().take(MAX_ERROR_LENGTH),
                kind = SyncRunRepository.TRANSLATIONS,
            )
            throw e
        }
    }

    /**
     * The best Portuguese printing of each card in [catalog], the [PrintingKey] of every Portuguese printing of
     * each one, and how many Portuguese printings were read.
     * Most of the ~550k lines are other languages: a line without the `"lang":"pt"` marker is dropped before
     * it is parsed, which is what keeps this affordable on 0.1 CPU.
     */
    private fun pickTranslations(input: InputStream, catalog: Map<String, String>): Picked {
        val reader = jsonMapper.readerFor(ScryfallCard::class.java)
        val best = HashMap<String, TranslationRecord>()
        val keys = HashMap<String, MutableSet<String>>()
        var printings = 0
        input.bufferedReader(Charsets.UTF_8).useLines { lines ->
            lines.filter { LANG_MARKER in it }.forEach { line ->
                val card = reader.readValue<ScryfallCard>(line)
                if (card.lang != LANG || card.layout in CardRecord.EXTRA_LAYOUTS) return@forEach
                printings++
                val englishName = card.oracleId?.let(catalog::get) ?: return@forEach
                if (card.set != null && card.collectorNumber != null) {
                    keys.getOrPut(card.oracleId) { HashSet() } += PrintingKey.of(card.set, card.collectorNumber)
                }
                val translation = TranslationRecord.from(card, englishName) ?: return@forEach
                best.merge(translation.oracleId, translation) { a, b -> TranslationRecord.best(a, b) }
            }
        }
        return Picked(best.values, keys, printings)
    }

    private data class Picked(
        val translations: Collection<TranslationRecord>,
        val keys: Map<String, Set<String>>,
        val read: Int,
    )

    private companion object {
        const val LANG = "pt"
        const val LANG_MARKER = "\"lang\":\"$LANG\""
        const val MAX_ERROR_LENGTH = 2_000
    }
}

sealed interface TranslationSyncResult {
    /** `translation-sync.enabled=false`. */
    data object Disabled : TranslationSyncResult

    /** The last successful sync is newer than `translation-sync.max-age`. */
    data object Fresh : TranslationSyncResult

    /** No catalog yet: translations attach to catalog cards, so the catalog sync has to run first. */
    data object EmptyCatalog : TranslationSyncResult

    /** Another translation sync holds the lock. */
    data object AlreadyRunning : TranslationSyncResult

    data class Completed(
        /** Cards with a Portuguese translation. */
        val translations: Int,
        /** Portuguese printings read (several per card, some outside the catalog or with nothing translated). */
        val printings: Int,
        val duration: Duration,
    ) : TranslationSyncResult
}
