package com.victor.mtgcardsearch.sync.service

import com.victor.mtgcardsearch.sync.client.ScryfallCard
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import tools.jackson.module.kotlin.jacksonMapperBuilder

/** Maps real Portuguese printings (src/test/resources/scryfall/all-cards-sample.jsonl, from the 2026-10-15 All Cards bulk). */
class TranslationRecordTests {

    private val printings: List<ScryfallCard> = javaClass.getResourceAsStream("/scryfall/all-cards-sample.jsonl")!!
        .use { input -> jacksonMapperBuilder().build().readerFor(ScryfallCard::class.java).readValues<ScryfallCard>(input).readAll() }

    private fun printing(name: String, set: String) = printings.single { it.name == name && it.set == set }

    private fun record(name: String, set: String) = TranslationRecord.from(printing(name, set), name)

    @Test
    fun `maps a single-face card from its top-level printed fields`() {
        val bolt = record("Lightning Bolt", "clb")!!

        assertThat(bolt.lang).isEqualTo("pt")
        assertThat(bolt.printedName).isEqualTo("Raio")
        assertThat(bolt.printedTypeLine).isEqualTo("Mágica Instantânea")
        assertThat(bolt.printedText).isEqualTo("Raio causa 3 pontos de dano a qualquer alvo.")
        assertThat(bolt.nameTranslated).isTrue()
        assertThat(bolt.faces).isEmpty()
        assertThat(bolt.imageUrl).startsWith("https://cards.scryfall.io/normal/")
        assertThat(bolt.setCode).isEqualTo("clb")
        assertThat(bolt.artist).isEqualTo(printing("Lightning Bolt", "clb").artist).isNotBlank()
    }

    @Test
    fun `joins the printed fields of each face, like the catalog joins the English ones`() {
        val giant = record("Bonecrusher Giant // Stomp", "clb")!!

        assertThat(giant.printedName).isEqualTo("Gigante Esmaga-ossos // Pisar")
        assertThat(giant.printedTypeLine).isEqualTo("Criatura — Gigante // Mágica instantânea — Aventura")
        assertThat(giant.printedText).startsWith("Toda vez que Gigante Esmaga-ossos").contains("\n//\nNenhum dano pode ser prevenido")
        assertThat(giant.faces.map { it.faceIndex to it.printedName }).containsExactly(0 to "Gigante Esmaga-ossos", 1 to "Pisar")
        assertThat(giant.imageUrl).isNotNull() // an adventure has one image, at the top
        assertThat(giant.faces.map { it.imageUrl }).containsOnlyNulls()
    }

    @Test
    fun `keeps each face's image on a double-faced card`() {
        val delver = record("Delver of Secrets // Insectile Aberration", "isd")!!

        assertThat(delver.printedName).isEqualTo("Investigador de Segredos // Aberração Insetídea")
        assertThat(delver.faces.map { it.printedText }).containsExactly(delver.printedText!!.substringBefore("\n//\n"), "Voar")
        assertThat(delver.faces.map { it.imageUrl }).doesNotContainNull().doesNotHaveDuplicates()
        assertThat(delver.imageUrl).isEqualTo(delver.faces[0].imageUrl)
        assertThat(delver.artist).isEqualTo(printing("Delver of Secrets // Insectile Aberration", "isd").cardFaces[0].artist).isNotBlank()
    }

    @Test
    fun `drops the images when Scryfall only has a placeholder`() {
        val fireIce = record("Fire // Ice", "apc")!!

        assertThat(fireIce.printedName).isEqualTo("Fogo // Gelo")
        assertThat(fireIce.printedText).isNull() // this printing has no text in Portuguese
        assertThat(fireIce.imageUrl).isNull()
        assertThat(fireIce.faces.map { it.imageUrl }).containsOnlyNulls()
    }

    @Test
    fun `flags a printing that kept the English name`() {
        val mid = record("Delver of Secrets // Insectile Aberration", "mid")!!

        assertThat(mid.printedName).isEqualTo("Delver of Secrets // Insectile Aberration")
        assertThat(mid.nameTranslated).isFalse()
        assertThat(mid.printedText).startsWith("No início de sua manutenção") // the text is still worth keeping
    }

    @Test
    fun `skips a printing with nothing in Portuguese`() {
        val english = printings.single { it.name == "Black Lotus" }

        assertThat(TranslationRecord.from(english, "Black Lotus")).isNull()
    }

    @Test
    fun `prefers a translated name, then the newest printing`() {
        val isd = record("Delver of Secrets // Insectile Aberration", "isd")!!
        val mid = record("Delver of Secrets // Insectile Aberration", "mid")!!
        assertThat(TranslationRecord.best(mid, isd)).isSameAs(isd)
        assertThat(TranslationRecord.best(isd, mid)).isSameAs(isd)

        val clb = record("Bonecrusher Giant // Stomp", "clb")!!
        val eld = record("Bonecrusher Giant // Stomp", "eld")!!
        assertThat(TranslationRecord.best(eld, clb)).isSameAs(clb)
        assertThat(TranslationRecord.best(clb, eld)).isSameAs(clb)
    }

    @Test
    fun `prefers printed text, then a real image`() {
        val base = record("Lightning Bolt", "clb")!!
        val noText = base.copy(printedText = null, releasedAt = base.releasedAt!!.plusYears(1))
        val noImage = base.copy(imageUrl = null, releasedAt = base.releasedAt.plusYears(1))

        assertThat(TranslationRecord.best(noText, base)).isSameAs(base)
        assertThat(TranslationRecord.best(noImage, base)).isSameAs(base)
    }
}
