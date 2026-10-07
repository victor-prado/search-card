package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallCard
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonMapperBuilder
import java.math.BigDecimal
import java.time.LocalDate

/** Maps real Oracle Cards objects (src/test/resources/scryfall/oracle-cards-sample.jsonl, from the 2026-10-07 bulk). */
class CardRecordTests {

    private val cards: Map<String, ScryfallCard> = javaClass.getResourceAsStream("/scryfall/oracle-cards-sample.jsonl")!!
        .use { input -> jacksonMapperBuilder().build().readerFor(ScryfallCard::class.java).readValues<ScryfallCard>(input).readAll() }
        .associateBy { it.name }

    private fun record(name: String) = CardRecord.from(cards.getValue(name))!!

    @Test
    fun `maps a normal card`() {
        val lotus = record("Black Lotus")

        assertThat(lotus.oracleId).isNotBlank()
        assertThat(lotus.layout).isEqualTo("normal")
        assertThat(lotus.manaCost).isEqualTo("{0}")
        assertThat(lotus.cmc).isEqualByComparingTo("0")
        assertThat(lotus.typeLine).isEqualTo("Artifact")
        assertThat(lotus.oracleText).contains("Add three mana of any one color.")
        assertThat(lotus.colors).isEmpty()
        assertThat(lotus.rarity).isEqualTo("bonus") // rarity of the representative printing
        assertThat(lotus.releasedAt).isBefore(LocalDate.now())
        assertThat(lotus.imageUrl).startsWith("https://cards.scryfall.io/normal/")
        assertThat(lotus.artist).isEqualTo("Chris Rahn")
        assertThat(lotus.priceUsd).isNull()
        assertThat(lotus.legalities).containsEntry("vintage", "restricted").containsEntry("legacy", "banned")
        assertThat(lotus.faces).isEmpty()
    }

    @Test
    fun `fills a transform card's missing top-level fields from its faces`() {
        val delver = record("Delver of Secrets // Insectile Aberration")

        assertThat(delver.manaCost).isEqualTo("{U}") // the back face has no cost
        assertThat(delver.colors).containsExactly("U")
        assertThat(delver.oracleText).contains("At the beginning of your upkeep").contains("\n//\n").endsWith("Flying")
        assertThat(delver.imageUrl).isEqualTo(delver.faces[0].imageUrl).isNotNull()
        assertThat(delver.priceUsd).isEqualByComparingTo(BigDecimal("0.33"))
        assertThat(delver.faces.map { it.faceIndex to it.name })
            .containsExactly(0 to "Delver of Secrets", 1 to "Insectile Aberration")
        assertThat(delver.faces[1].manaCost).isNull()
        assertThat(delver.faces[1].imageUrl).isNotNull().isNotEqualTo(delver.faces[0].imageUrl)
    }

    @Test
    fun `keeps a split card's own fields and stores both halves as faces`() {
        val fireIce = record("Fire // Ice")

        assertThat(fireIce.manaCost).isEqualTo("{1}{R} // {1}{U}")
        assertThat(fireIce.colors).containsExactly("R", "U")
        assertThat(fireIce.oracleText).contains("Fire deals 2 damage").contains("Tap target permanent")
        assertThat(fireIce.faces.map { it.name }).containsExactly("Fire", "Ice")
        assertThat(fireIce.faces.map { it.imageUrl }).containsOnlyNulls() // one shared image, on the card
        assertThat(fireIce.imageUrl).isNotNull()
    }

    @Test
    fun `maps an adventure card with both parts`() {
        val giant = record("Bonecrusher Giant // Stomp")

        assertThat(giant.faces.map { it.name to it.manaCost })
            .containsExactly("Bonecrusher Giant" to "{2}{R}", "Stomp" to "{1}{R}")
        assertThat(giant.oracleText).contains("Damage can't be prevented this turn")
    }

    @Test
    fun `keeps power, toughness and colors per face`() {
        val delver = record("Delver of Secrets // Insectile Aberration")

        assertThat(delver.power).isNull() // only on the faces
        assertThat(delver.faces.map { Triple(it.power, it.toughness, it.colors) })
            .containsExactly(Triple("1", "1", listOf("U")), Triple("3", "2", listOf("U")))
        assertThat(delver.faces.map { it.colorIndicator }).containsExactly(null, listOf("U")) // back face has no cost
    }

    @Test
    fun `keeps power and toughness on single-faced and adventure cards`() {
        val giant = record("Bonecrusher Giant // Stomp")

        assertThat(giant.power to giant.toughness).isEqualTo("4" to "3")
        assertThat(giant.faces.map { it.power }).containsExactly("4", null)
        assertThat(record("Black Lotus").let { listOf(it.power, it.toughness, it.loyalty, it.defense) }).containsOnlyNulls()
    }

    @Test
    fun `keeps Gleemax's huge mana value`() {
        assertThat(record("Gleemax").cmc).isEqualByComparingTo("1000000")
    }

    @Test
    fun `skips extras that are not game cards`() {
        assertThat(CardRecord.from(cards.getValue("Brightglass Gearhulk // Brightglass Gearhulk"))).isNull() // art series
        assertThat(CardRecord.from(cards.getValue("Tyranid"))).isNull() // token
    }

    @Test
    fun `skips objects without an oracle id`() {
        assertThat(CardRecord.from(cards.getValue("Black Lotus").copy(oracleId = null))).isNull()
    }
}
