package com.victor.mtgcardsearch.card.repository

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.card.domain.CardFace
import com.victor.mtgcardsearch.price.domain.PriceHistory
import com.victor.mtgcardsearch.price.repository.PriceHistoryRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager
import org.springframework.data.domain.PageRequest
import java.math.BigDecimal
import java.time.LocalDate

/** Runs against the real Postgres (pg_trgm + Flyway V1). Needs the local database up. */
@DataJpaTest
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class CardRepositoryTests(
    @Autowired private val em: TestEntityManager,
    @Autowired private val cards: CachedCardRepository,
    @Autowired private val faces: CardFaceRepository,
    @Autowired private val prices: PriceHistoryRepository,
) {
    private lateinit var delver: CachedCard

    @BeforeEach
    fun seed() {
        listOf(
            "Black Lotus", "Lotus Petal", "Lotus Bloom", "Lotus Blossom", "Lightning Bolt", "Lightning Blast",
            "Lightning Helix", "Chain Lightning", "Blacker Lotus", "Bolt Bend", "100% Raw Deal",
        )
            .forEachIndexed { i, name -> em.persist(card("id-$i", name)) }

        delver = card("id-delver", "Delver of Secrets // Insectile Aberration", layout = "transform")
        delver.addFace(CardFace(faceIndex = 1, name = "Insectile Aberration"))
        delver.addFace(CardFace(faceIndex = 0, name = "Delver of Secrets"))
        em.persist(delver)

        val today = LocalDate.of(2026, 10, 7)
        (0L..99L).forEach { daysAgo ->
            em.persist(PriceHistory(delver, today.minusDays(daysAgo), BigDecimal("0.25")))
        }
        em.flush()
        em.clear()
    }

    @Test
    fun `fuzzy name search tolerates typos`() {
        val names = cards.findByNameFuzzy("Blak Lotus", PageRequest.of(0, 10)).content.map { it.name }

        assertThat(names.first()).isEqualTo("Black Lotus")
        assertThat(names).doesNotContain("Lightning Bolt")
    }

    @Test
    fun `fuzzy name search ranks the closest whole name above names sharing one word`() {
        // On the real catalog, plain word similarity put "Lotus Bloom" above "Black Lotus"
        assertThat(cards.findByNameFuzzy("blak lotus", PageRequest.of(0, 3)).content.map { it.name })
            .startsWith("Black Lotus")
    }

    @Test
    fun `fuzzy name search ranks the exact name first, then names starting with the query`() {
        assertThat(cards.findByNameFuzzy("lightning bolt", PageRequest.of(0, 1)).content.map { it.name })
            .containsExactly("Lightning Bolt")
        val lightnin = cards.findByNameFuzzy("lightnin", PageRequest.of(0, 10)).content.map { it.name }
        assertThat(lightnin.take(3)).containsExactlyInAnyOrder("Lightning Blast", "Lightning Bolt", "Lightning Helix")
        assertThat(lightnin.last()).isEqualTo("Chain Lightning")
    }

    @Test
    fun `fuzzy name search matches a word inside a longer name`() {
        val names = cards.findByNameFuzzy("bolt", PageRequest.of(0, 10)).content.map { it.name }

        assertThat(names).contains("Lightning Bolt", "Bolt Bend").doesNotContain("Black Lotus")
    }

    @Test
    fun `fuzzy name search pages with the right total`() {
        val page = cards.findByNameFuzzy("lotus", PageRequest.of(0, 2))

        assertThat(page.content).hasSize(2)
        assertThat(page.totalElements).isEqualTo(5)
    }

    @Test
    fun `prefix search is case-insensitive, alphabetical and limited`() {
        assertThat(cards.findByNamePrefix("light", 10).map { it.name })
            .containsExactly("Lightning Blast", "Lightning Bolt", "Lightning Helix")
        assertThat(cards.findByNamePrefix("l", 1)).hasSize(1)
    }

    @Test
    fun `prefix search treats LIKE wildcards in the input literally`() {
        assertThat(cards.findByNamePrefix("100%", 10).map { it.name }).containsExactly("100% Raw Deal")
        assertThat(cards.findByNamePrefix("%", 10)).isEmpty()
        assertThat(cards.findByNamePrefix("_lack", 10)).isEmpty()
    }

    @Test
    fun `finds a card by oracle id`() {
        assertThat(cards.findByOracleId("oracle-id-delver")?.id).isEqualTo("id-delver")
        assertThat(cards.findByOracleId("missing")).isNull()
    }

    @Test
    fun `returns faces ordered by face index`() {
        assertThat(faces.findByCardIdOrderByFaceIndex("id-delver").map { it.faceIndex to it.name })
            .containsExactly(0 to "Delver of Secrets", 1 to "Insectile Aberration")
        assertThat(faces.findByCardIdOrderByFaceIndex("id-0")).isEmpty()
    }

    @Test
    fun `returns price history since a date, oldest first`() {
        val since = LocalDate.of(2026, 10, 7).minusDays(29)
        val points = prices.findRecentByCardId("id-delver", since)

        assertThat(points).hasSize(30)
        assertThat(points.first().capturedAt).isEqualTo(since)
        assertThat(points.map { it.capturedAt }).isSorted()
        assertThat(prices.findRecentByCardId("id-0", since)).isEmpty()
    }

    @Test
    fun `checks whether a day's snapshot exists`() {
        assertThat(prices.existsByCardIdAndCapturedAt("id-delver", LocalDate.of(2026, 10, 7))).isTrue()
        assertThat(prices.existsByCardIdAndCapturedAt("id-delver", LocalDate.of(2026, 10, 8))).isFalse()
    }

    private fun card(id: String, name: String, layout: String = "normal") = CachedCard(
        id = id,
        oracleId = "oracle-$id",
        name = name,
        layout = layout,
        colorIdentity = emptyList(),
        legalities = mapOf("vintage" to "legal"),
    )
}
