package com.victor.mtgcardsearch.card.service

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.card.domain.CardDetail
import com.victor.mtgcardsearch.card.domain.CardFace
import jakarta.persistence.EntityManager
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset
import kotlin.random.Random

/** Runs against the test database (rolled back after each test). */
@SpringBootTest
@Transactional
class CardDetailServiceTests(
    @Autowired private val service: CardDetailService,
    @Autowired private val em: EntityManager,
) {
    @BeforeEach
    fun seed() {
        val delver = CachedCard(
            id = "delver-id",
            oracleId = "delver-oracle",
            name = "Delver of Secrets // Insectile Aberration",
            layout = "transform",
            manaCost = "{U}",
            cmc = BigDecimal("1.00"),
            typeLine = "Creature — Human Wizard // Creature — Human Insect",
            oracleText = "At the beginning of your upkeep, look at the top card of your library.\n//\nFlying",
            colors = listOf("U"),
            colorIdentity = listOf("U"),
            rarity = "common",
            setCode = "isd",
            releasedAt = LocalDate.of(2011, 9, 30),
            imageUrl = "https://img.test/delver-front.jpg",
            artist = "Nils Hamm",
            priceUsd = BigDecimal("0.33"),
            // Deliberately out of order, plus a format Scryfall might add in the future
            legalities = mapOf("pauper" to "legal", "zzz_new" to "legal", "standard" to "not_legal", "modern" to "legal", "commander" to "legal"),
            updatedAt = OffsetDateTime.of(2026, 10, 7, 9, 1, 59, 0, ZoneOffset.UTC),
        )
        delver.addFace(
            CardFace(1, "Insectile Aberration", typeLine = "Creature — Human Insect", oracleText = "Flying",
                power = "3", toughness = "2", colors = listOf("U"), colorIndicator = listOf("U"),
                imageUrl = "https://img.test/delver-back.jpg"),
        )
        delver.addFace(
            CardFace(0, "Delver of Secrets", manaCost = "{U}", typeLine = "Creature — Human Wizard",
                oracleText = "At the beginning of your upkeep, look at the top card of your library.",
                power = "1", toughness = "1", colors = listOf("U"), imageUrl = "https://img.test/delver-front.jpg"),
        )
        em.persist(delver)
        em.persist(
            CachedCard(
                id = "jace-id", oracleId = "jace-oracle", name = "Jace Beleren", manaCost = "{1}{U}{U}",
                cmc = BigDecimal(3), typeLine = "Legendary Planeswalker — Jace", loyalty = "3",
                colors = listOf("U"), colorIdentity = listOf("U"), legalities = mapOf("commander" to "legal"),
            ),
        )
        em.flush()
        em.clear()
    }

    @Test
    fun `returns the card with all its fields`() {
        val delver = service.getCardDetail("delver-id")!!

        assertThat(delver.oracleId).isEqualTo("delver-oracle")
        assertThat(delver.layout).isEqualTo("transform")
        assertThat(delver.manaCost).isEqualTo("{U}")
        assertThat(delver.cmc).isEqualByComparingTo("1")
        assertThat(delver.colors).containsExactly("U")
        assertThat(delver.colorIdentity).containsExactly("U")
        assertThat(delver.rarity to delver.setCode).isEqualTo("common" to "isd")
        assertThat(delver.releasedAt).isEqualTo(LocalDate.of(2011, 9, 30))
        assertThat(delver.imageUrl).isEqualTo("https://img.test/delver-front.jpg")
        assertThat(delver.artist).isEqualTo("Nils Hamm")
        assertThat(delver.priceUsd).isEqualByComparingTo("0.33")
        assertThat(delver.updatedAt?.toInstant()).isEqualTo(OffsetDateTime.of(2026, 10, 7, 9, 1, 59, 0, ZoneOffset.UTC).toInstant())
    }

    @Test
    fun `returns the faces in order, with power, toughness and colors`() {
        val faces = service.getCardDetail("delver-id")!!.faces

        assertThat(faces).containsExactly(
            CardDetail.Face(0, "Delver of Secrets", "{U}", "Creature — Human Wizard",
                "At the beginning of your upkeep, look at the top card of your library.", "1", "1", null, null,
                listOf("U"), null, "https://img.test/delver-front.jpg"),
            CardDetail.Face(1, "Insectile Aberration", null, "Creature — Human Insect", "Flying", "3", "2", null, null,
                listOf("U"), listOf("U"), "https://img.test/delver-back.jpg"),
        )
    }

    @Test
    fun `returns a single-faced card with no faces and its own stats`() {
        val jace = service.getCardDetail("jace-id")!!

        assertThat(jace.faces).isEmpty()
        assertThat(jace.loyalty).isEqualTo("3")
        assertThat(jace.power).isNull()
    }

    @Test
    fun `orders the legality table by popularity in Brazil, unknown formats last`() {
        assertThat(service.getCardDetail("delver-id")!!.legalities.toList()).containsExactly(
            "commander" to "legal", "pauper" to "legal", "standard" to "not_legal", "modern" to "legal", "zzz_new" to "legal",
        )
    }

    @Test
    fun `orders every known format, then the new ones alphabetically`() {
        val shuffled = (CardDetailService.FORMAT_ORDER + listOf("tlr", "abc")).shuffled(Random(61))
            .associateWith { "legal" }
        assertThat(CardDetailService.inPopularityOrder(shuffled).keys)
            .containsExactlyElementsOf(CardDetailService.FORMAT_ORDER + listOf("abc", "tlr"))
        assertThat(CardDetailService.FORMAT_ORDER.take(4)).containsExactly("commander", "pauper", "standard", "modern")
    }

    @Test
    fun `also finds a card by its oracle id`() {
        assertThat(service.getCardDetail("delver-oracle")?.id).isEqualTo("delver-id")
    }

    @Test
    fun `returns null for an unknown id`() {
        assertThat(service.getCardDetail("missing")).isNull()
    }
}
