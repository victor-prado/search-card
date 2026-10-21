package com.victor.mtgcardsearch.usage.service

import com.victor.mtgcardsearch.usage.repository.CardViewKey
import com.victor.mtgcardsearch.usage.repository.DailyKey
import com.victor.mtgcardsearch.usage.repository.EventKey
import com.victor.mtgcardsearch.usage.repository.UsageCounts
import com.victor.mtgcardsearch.usage.repository.UsageWriter
import com.victor.mtgcardsearch.usage.repository.ZeroResultKey
import jakarta.annotation.PreDestroy
import org.slf4j.LoggerFactory
import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component
import java.time.Clock
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.temporal.TemporalAdjusters
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.LongAdder
import java.util.concurrent.locks.ReentrantReadWriteLock
import kotlin.concurrent.read
import kotlin.concurrent.write

/**
 * Counts in memory and adds them to the database once a minute (and on shutdown), so a search never
 * waits for a write. A crash loses at most a minute of counts; a failed write keeps them for the next
 * try. Days and weeks in [UsageProperties.zone], weeks from Monday.
 */
@Component
class UsageCounter(
    private val properties: UsageProperties,
    private val writer: UsageWriter,
    private val clock: Clock,
) {
    private val lock = ReentrantReadWriteLock()
    private var pending = Pending()
    private var lastCleanup: LocalDate? = null

    fun today(): LocalDate = LocalDate.now(clock.withZone(properties.zone))

    fun weekOf(day: LocalDate): LocalDate = day.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))

    fun metric(metric: String) = add { daily(DailyKey(today(), metric)) }

    fun event(name: String, props: String) = add { events(EventKey(today(), name, props)) }

    fun cardView(cardId: String) = add { cardViews(CardViewKey(weekOf(today()), cardId)) }

    fun zeroResult(mode: String, term: String) = add { zeroResults(ZeroResultKey(weekOf(today()), mode, term)) }

    private inline fun add(adder: Pending.() -> LongAdder) {
        if (!properties.enabled) return
        lock.read { pending.adder().increment() }
    }

    /** Writes what was counted since the last flush; once a day, also forgets old empty-result terms. */
    @Scheduled(fixedDelayString = "\${usage.flush-interval-ms:60000}", initialDelayString = "\${usage.flush-interval-ms:60000}")
    fun flush() {
        if (!properties.enabled) return
        if (write()) cleanUp()
    }

    /**
     * On shutdown, only what is pending: nothing touches the database when nothing was counted (the
     * Dockerfile's CDS training run starts and stops the app without one).
     */
    @PreDestroy
    fun flushOnShutdown() {
        if (properties.enabled) write()
    }

    /** False when the write failed (the counts are kept for the next try). */
    private fun write(): Boolean {
        val taken = lock.write { pending.also { pending = Pending() } }.snapshot()
        if (taken.isEmpty()) return true
        return try {
            writer.add(taken)
            true
        } catch (e: Exception) {
            log.warn("Could not write usage counts; keeping them for the next try", e)
            lock.read { pending.merge(taken) }
            false
        }
    }

    private fun cleanUp() {
        val today = today()
        if (lastCleanup == today) return
        try {
            writer.deleteZeroResultsBefore(weekOf(today).minusWeeks(properties.zeroResultWeeks - 1))
            lastCleanup = today
        } catch (e: Exception) {
            log.warn("Could not forget old empty-result search terms; trying again on the next flush", e)
        }
    }

    private class Pending {
        private val daily = ConcurrentHashMap<DailyKey, LongAdder>()
        private val events = ConcurrentHashMap<EventKey, LongAdder>()
        private val cardViews = ConcurrentHashMap<CardViewKey, LongAdder>()
        private val zeroResults = ConcurrentHashMap<ZeroResultKey, LongAdder>()

        fun daily(key: DailyKey): LongAdder = daily.computeIfAbsent(key) { LongAdder() }
        fun events(key: EventKey): LongAdder = events.computeIfAbsent(key) { LongAdder() }
        fun cardViews(key: CardViewKey): LongAdder = cardViews.computeIfAbsent(key) { LongAdder() }
        fun zeroResults(key: ZeroResultKey): LongAdder = zeroResults.computeIfAbsent(key) { LongAdder() }

        fun snapshot() = UsageCounts(daily.sums(), events.sums(), cardViews.sums(), zeroResults.sums())

        fun merge(counts: UsageCounts) {
            counts.daily.forEach { (key, value) -> daily(key).add(value) }
            counts.events.forEach { (key, value) -> events(key).add(value) }
            counts.cardViews.forEach { (key, value) -> cardViews(key).add(value) }
            counts.zeroResults.forEach { (key, value) -> zeroResults(key).add(value) }
        }

        private fun <K> Map<K, LongAdder>.sums(): Map<K, Long> = mapValues { it.value.sum() }
    }

    private companion object {
        val log = LoggerFactory.getLogger(UsageCounter::class.java)
    }
}
