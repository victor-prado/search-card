package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallCard
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonMapperBuilder
import java.math.BigDecimal
import java.time.LocalDate

/** Maps real printings (src/test/resources/scryfall/default-cards-sample.jsonl, trimmed from the 2026-11-30 Default Cards bulk). */
class PrintingRecordTests {

    private val lines: List<ScryfallCard> = javaClass.getResourceAsStream("/scryfall/default-cards-sample.jsonl")!!
        .use { input -> jacksonMapperBuilder().build().readerFor(ScryfallCard::class.java).readValues<ScryfallCard>(input).readAll() }

    private val catalog = lines.mapNotNull { it.oracleId }.toSet()

    private fun line(name: String, set: String) = lines.single { it.name.startsWith(name) && it.set == set }

    @Test
    fun `maps a single-image printing`() {
        val fire = PrintingRecord.from(line("Fire // Ice", "apc"), catalog)!!

        assertThat(fire.setCode).isEqualTo("apc")
        assertThat(fire.setName).isEqualTo("Apocalypse")
        assertThat(fire.collectorNumber).isEqualTo("128")
        assertThat(fire.lang).isEqualTo("en")
        assertThat(fire.releasedAt).isEqualTo(LocalDate.of(2001, 6, 4))
        assertThat(fire.rarity).isEqualTo("uncommon")
        assertThat(fire.imageUrl).startsWith("https://cards.scryfall.io/normal/")
        assertThat(fire.faces).isEmpty()
        assertThat(fire.artist).isNotBlank()
        assertThat(fire.priceUsd).isEqualByComparingTo(BigDecimal("3.35"))
    }

    @Test
    fun `keeps the image and artist of each face of a transforming card`() {
        val delver = PrintingRecord.from(line("Delver", "mid"), catalog)!!

        assertThat(delver.faces.map { it.faceIndex }).containsExactly(0, 1)
        assertThat(delver.faces).allSatisfy { assertThat(it.imageUrl).startsWith("https://cards.scryfall.io/normal/") }
        assertThat(delver.imageUrl).isEqualTo(delver.faces[0].imageUrl)
        assertThat(delver.artist).isEqualTo(delver.faces[0].artist).isNotBlank()
    }

    @Test
    fun `keeps a printing without price`() {
        assertThat(PrintingRecord.from(line("Black Lotus", "lea"), catalog)!!.priceUsd).isNull()
    }

    @Test
    fun `leaves out online-only printings, extras and cards outside the catalog`() {
        assertThat(PrintingRecord.from(line("Fire // Ice", "prm"), catalog)).isNull()
        assertThat(PrintingRecord.from(line("Tyranid", "t40k"), catalog)).isNull()
        assertThat(PrintingRecord.from(line("Brightglass Gearhulk", "adft"), catalog)).isNull()
        assertThat(PrintingRecord.from(line("Lightning Bolt", "m11"), catalog - line("Lightning Bolt", "m11").oracleId!!)).isNull()
    }
}
