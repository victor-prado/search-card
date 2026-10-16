package com.victor.mtgcardsearch.card.service

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.card.domain.SearchCriteria
import jakarta.persistence.EntityManager
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional

/**
 * Ranking of name search and autocomplete on real card names that compete for the same query — the
 * cases found by probing the full catalog (see docs/performance.md). Rolled back after each test.
 */
@SpringBootTest
@Transactional
class SearchRelevanceTests(
    @Autowired private val service: CardSearchService,
    @Autowired private val em: EntityManager,
) {
    @BeforeEach
    fun seed() {
        listOf(
            "Black Lotus", "Lotus Bloom", "Lotus Blossom", "Lotus Petal",
            "Lightning Bolt", "Lightning Axe", "Lightning Helix", "Chain Lightning", "Bolt Bend", "Boltwave",
            "Bonecrusher Giant // Stomp", "Stomp and Howl", "Stomping Ground", "Stomper Cub",
            "Delver of Secrets // Insectile Aberration", "Deadly Insect", "Innocuous Insect", "Ichor Aberration",
            "Brainstorm", "Brainstone", "Harmonized Trio // Brainstorm",
            "Swords to Plowshares", "Emeritus of Truce // Swords to Plowshares",
            "Fire // Ice", "Start // Fire", "Fire Imp", "Fireball", "Inner Fire",
            "Sol Ring", "Solemn Simulacrum", "Counterspell", "Spell Pierce",
            "Who // What // When // Where // Why",
        ).forEach { em.persist(card(it)) }
        em.flush()
        // Official Portuguese names (PRD §3.5), from the 2026-10-15 All Cards bulk
        mapOf(
            "Lightning Bolt" to "Raio", "Lightning Helix" to "Hélice de Raios", "Chain Lightning" to "Relâmpago em Cadeia",
            "Counterspell" to "Contramágica", "Sol Ring" to "Anel Solar", "Bonecrusher Giant // Stomp" to "Gigante Esmaga-ossos // Pisar",
            "Delver of Secrets // Insectile Aberration" to "Investigador de Segredos // Aberração Insetídea",
            "Brainstorm" to "Tempestade Cerebral", "Fire // Ice" to "Fogo // Gelo", // Black Lotus was never printed in Portuguese
        ).forEach { (name, printedName) ->
            em.createNativeQuery(
                "INSERT INTO card_translations (oracle_id, lang, printed_name) SELECT oracle_id, 'pt', ?1 FROM cached_cards WHERE name = ?2",
            ).setParameter(1, printedName).setParameter(2, name).executeUpdate()
        }
    }

    // ─── search ─────────────────────────────────────────────

    @Test
    fun `typos still find the intended card first`() {
        assertThat(top("blak lotus")).isEqualTo("Black Lotus")
        assertThat(top("sol rng")).isEqualTo("Sol Ring")
        assertThat(top("lightnin bolt")).isEqualTo("Lightning Bolt")
        assertThat(top("counterspel")).isEqualTo("Counterspell")
    }

    @Test
    fun `known trigram limits - swapped letters and a typo in a half-typed word`() {
        // Documented in docs/performance.md; if the ranking gets smarter, update these
        assertThat(top("brainstrom")).isEqualTo("Brainstone")
        assertThat(suggest("blak lot")).isEmpty()
    }

    @Test
    fun `an exact name beats a card that has it as one of its faces`() {
        assertThat(names("brainstorm")).startsWith("Brainstorm", "Harmonized Trio // Brainstorm")
        assertThat(names("swords to plowshares")).startsWith("Swords to Plowshares", "Emeritus of Truce // Swords to Plowshares")
    }

    @Test
    fun `an exact face name beats names that only start with it`() {
        assertThat(top("stomp")).isEqualTo("Bonecrusher Giant // Stomp")
        assertThat(top("fire")).isEqualTo("Fire // Ice")
        assertThat(names("fire")).startsWith("Fire // Ice", "Start // Fire")
        assertThat(top("why")).isEqualTo("Who // What // When // Where // Why")
    }

    @Test
    fun `a back face name finds its card first, even with a typo`() {
        assertThat(top("insectile")).isEqualTo("Delver of Secrets // Insectile Aberration")
        assertThat(top("insectile aberation")).isEqualTo("Delver of Secrets // Insectile Aberration")
    }

    @Test
    fun `names starting with the query come before names that only contain it`() {
        assertThat(names("lightning")).containsSubsequence("Lightning Bolt", "Chain Lightning")
        assertThat(names("lightning").indexOf("Chain Lightning")).isEqualTo(3)
        assertThat(names("bolt")).startsWith("Bolt Bend", "Boltwave").contains("Lightning Bolt")
    }

    @Test
    fun `full split names still match`() {
        assertThat(top("fire // ice")).isEqualTo("Fire // Ice")
        assertThat(top("Who // What // When // Where // Why")).isEqualTo("Who // What // When // Where // Why")
    }

    // ─── Portuguese names (PRD §3.5) ────────────────────────

    @Test
    fun `a Portuguese name finds its card first, with or without accents`() {
        assertThat(top("raio")).isEqualTo("Lightning Bolt")
        assertThat(top("contramagica")).isEqualTo("Counterspell")
        assertThat(top("anel solar")).isEqualTo("Sol Ring")
        assertThat(top("tempestade cerebral")).isEqualTo("Brainstorm")
        assertThat(top("relampago em cadeia")).isEqualTo("Chain Lightning")
    }

    @Test
    fun `a Portuguese face name finds its card first`() {
        assertThat(top("pisar")).isEqualTo("Bonecrusher Giant // Stomp")
        assertThat(top("aberracao insetidea")).isEqualTo("Delver of Secrets // Insectile Aberration")
        assertThat(top("gelo")).isEqualTo("Fire // Ice")
    }

    @Test
    fun `a Portuguese typo still finds the card`() {
        assertThat(top("contramagika")).isEqualTo("Counterspell")
        assertThat(top("investigador de segredo")).isEqualTo("Delver of Secrets // Insectile Aberration")
    }

    @Test
    fun `an exact Portuguese name beats one that only contains it`() {
        // "Raios" is a word of "Hélice de Raios" (Lightning Helix)
        assertThat(names("raio")).startsWith("Lightning Bolt")
        assertThat(names("hélice de raios")).startsWith("Lightning Helix")
    }

    @Test
    fun `cards without a translation rank as before`() {
        assertThat(top("blak lotus")).isEqualTo("Black Lotus")
        assertThat(names("brainstorm")).startsWith("Brainstorm", "Harmonized Trio // Brainstorm")
    }

    @Test
    fun `autocomplete mixes English and Portuguese prefixes alphabetically`() {
        assertThat(service.autocomplete("rel").map { it.name to it.matchedLang }.first())
            .isEqualTo("Chain Lightning" to "pt") // Relâmpago em Cadeia
        assertThat(service.autocomplete("hel").map { it.name to it.matchedLang }.first())
            .isEqualTo("Lightning Helix" to "pt")
        assertThat(service.autocomplete("pisar").map { it.name }).contains("Bonecrusher Giant // Stomp")
    }

    // ─── autocomplete ───────────────────────────────────────

    @Test
    fun `autocomplete lists prefixes alphabetically, then fuzzy matches`() {
        assertThat(suggest("light")).containsExactly(
            "Lightning Axe", "Lightning Bolt", "Lightning Helix", "Chain Lightning",
        )
        assertThat(suggest("stomp")).first().isEqualTo("Stomp and Howl")
        assertThat(suggest("stomp")).contains("Bonecrusher Giant // Stomp")
    }

    @Test
    fun `autocomplete with a typo falls back to fuzzy ranking`() {
        assertThat(suggest("blak lotus")).first().isEqualTo("Black Lotus")
        assertThat(suggest("insectile")).first().isEqualTo("Delver of Secrets // Insectile Aberration")
    }

    private fun names(q: String) = service.search(SearchCriteria.of(q = q), size = 50).content.map { it.name }

    private fun top(q: String) = names(q).firstOrNull()

    private fun suggest(q: String) = service.autocomplete(q).map { it.name }

    private fun card(name: String): CachedCard {
        val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        return CachedCard(id = "id-$slug", oracleId = "oracle-$slug", name = name, legalities = emptyMap())
    }
}
