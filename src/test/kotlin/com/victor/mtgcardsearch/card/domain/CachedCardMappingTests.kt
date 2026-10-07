package com.victor.mtgcardsearch.card.domain

import com.victor.mtgcardsearch.price.domain.PriceHistory
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import java.math.BigDecimal
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneOffset

/** Round-trips the entities through the real Postgres schema (Flyway V1). Needs the local database up. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CachedCardMappingTests(@Autowired private val em: TestEntityManager) {

    @Test
    fun `persists a transform card with its faces, JSONB fields and price history`() {
        val card = CachedCard(
            id = "test-delver-id",
            oracleId = "test-delver-oracle",
            name = "Delver of Secrets // Insectile Aberration",
            layout = "transform",
            manaCost = "{U}",
            cmc = BigDecimal("1.00"),
            typeLine = "Creature — Human Wizard // Creature — Human Insect",
            oracleText = "At the beginning of your upkeep, look at the top card of your library.\n\nFlying",
            colors = null,
            colorIdentity = listOf("U"),
            rarity = "common",
            setCode = "isd",
            releasedAt = LocalDate.of(2011, 9, 30),
            artist = "Nils Hamm",
            priceUsd = BigDecimal("0.25"),
            legalities = mapOf("legacy" to "legal", "standard" to "not_legal", "pauper" to "legal"),
            updatedAt = OffsetDateTime.of(2026, 10, 7, 6, 0, 0, 0, ZoneOffset.UTC),
        )
        card.addFace(CardFace(faceIndex = 1, name = "Insectile Aberration", typeLine = "Creature — Human Insect", oracleText = "Flying"))
        card.addFace(CardFace(faceIndex = 0, name = "Delver of Secrets", manaCost = "{U}", typeLine = "Creature — Human Wizard"))
        em.persist(card)
        em.persist(PriceHistory(card = card, capturedAt = LocalDate.of(2026, 10, 7), priceUsd = BigDecimal("0.25")))
        em.flush()
        em.clear()

        val loaded = em.find(CachedCard::class.java, "test-delver-id")!!

        assertThat(loaded.oracleId).isEqualTo("test-delver-oracle")
        assertThat(loaded.layout).isEqualTo("transform")
        assertThat(loaded.cmc).isEqualByComparingTo("1")
        assertThat(loaded.releasedAt).isEqualTo(LocalDate.of(2011, 9, 30))
        assertThat(loaded.artist).isEqualTo("Nils Hamm")
        assertThat(loaded.updatedAt?.toInstant()).isEqualTo(card.updatedAt?.toInstant())
        assertThat(loaded.colors).isNull()
        assertThat(loaded.colorIdentity).containsExactly("U")
        assertThat(loaded.legalities).containsEntry("legacy", "legal").containsEntry("standard", "not_legal").hasSize(3)
        assertThat(loaded.faces.map { it.faceIndex to it.name })
            .containsExactly(0 to "Delver of Secrets", 1 to "Insectile Aberration")

        val history = em.entityManager
            .createQuery("select p from PriceHistory p where p.card.id = :id", PriceHistory::class.java)
            .setParameter("id", "test-delver-id")
            .resultList
        assertThat(history).singleElement().satisfies({
            assertThat(it.capturedAt).isEqualTo(LocalDate.of(2026, 10, 7))
            assertThat(it.priceUsd).isEqualByComparingTo("0.25")
        })
    }

    @Test
    fun `stores JSONB as real JSON, so the legality GIN index can be queried`() {
        em.persist(
            CachedCard(
                id = "test-bolt-id",
                oracleId = "test-bolt-oracle",
                name = "Lightning Bolt",
                colors = listOf("R"),
                colorIdentity = listOf("R"),
                legalities = mapOf("commander" to "legal", "standard" to "not_legal"),
            ),
        )
        em.flush()

        val ids = em.entityManager
            .createNativeQuery("select id from cached_cards where legalities @> '{\"commander\":\"legal\"}' and colors @> '[\"R\"]'")
            .resultList

        assertThat(ids).containsExactly("test-bolt-id")
    }
}
