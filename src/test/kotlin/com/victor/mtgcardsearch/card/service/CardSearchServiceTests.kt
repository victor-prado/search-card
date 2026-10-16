package com.victor.mtgcardsearch.card.service

import com.victor.mtgcardsearch.card.domain.CachedCard
import com.victor.mtgcardsearch.card.domain.SearchCriteria
import com.victor.mtgcardsearch.card.repository.CardSearchRepository
import jakarta.persistence.EntityManager
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDate

/** Search over a small catalog in the test database (rolled back after each test). */
@SpringBootTest
@Transactional
class CardSearchServiceTests(
    @Autowired private val service: CardSearchService,
    @Autowired private val repository: CardSearchRepository,
    @Autowired private val em: EntityManager,
) {
    @BeforeEach
    fun seed() {
        listOf(
            card("Lightning Bolt", "{R}", 1, "Instant", "Lightning Bolt deals 3 damage to any target.", "R", "R", "common",
                legal("commander", "modern", "legacy"), "1.50", "1993-08-05"),
            card("Counterspell", "{U}{U}", 2, "Instant", "Counter target spell.", "U", "U", "uncommon",
                legal("commander", "legacy", "pauper"), "1.00", "1993-08-05"),
            card("Fire // Ice", "{1}{R} // {1}{U}", 4, "Instant // Instant",
                "Fire deals 2 damage divided as you choose among one or two targets.\n//\nTap target permanent.\nDraw a card.",
                "RU", "RU", "uncommon", legal("commander", "modern"), "0.15", "2001-04-16"),
            card("Sol Ring", "{1}", 1, "Artifact", "{T}: Add {C}{C}.", "", "", "uncommon",
                legal("commander") + mapOf("vintage" to "restricted", "legacy" to "banned"), "2.00", "1993-08-05"),
            card("Atraxa, Praetors' Voice", "{G}{W}{U}{B}", 4, "Legendary Creature — Phyrexian Angel Horror",
                "Flying, vigilance, deathtouch, lifelink\nAt the beginning of your end step, proliferate.", "WUBG", "WUBG",
                "mythic", legal("commander", "legacy"), "30.00", "2016-11-11"),
            card("Llanowar Elves", "{G}", 1, "Creature — Elf Druid", "{T}: Add {G}.", "G", "G", "common",
                legal("commander", "legacy", "pauper"), "0.30", "1993-08-05"),
            card("Delver of Secrets // Insectile Aberration", "{U}", 1, "Creature — Human Wizard // Creature — Human Insect",
                "At the beginning of your upkeep, look at the top card of your library.\n//\nFlying", "U", "U", "common",
                legal("pauper"), null, "2011-09-30"),
            card("Kenrith, the Returned King", "{4}{W}", 5, "Legendary Creature — Human Noble",
                "{4}{U}: Target player draws a card.", "W", "WUBRG", "mythic", legal("commander"), "1.00", "2019-10-04"),
            card("Gleemax", "{1000000}", 1_000_000, "Legendary Artifact", "You choose all targets for all spells and abilities.",
                "", "", "rare", emptyMap(), null, null),
        ).forEach(em::persist)
        em.flush()
        translate("Lightning Bolt", "Raio", "Raio causa 3 pontos de dano a qualquer alvo.")
        translate("Counterspell", "Contramágica", "Anule a mágica alvo.")
        translate("Llanowar Elves", "Elfos de Llanowar")
    }

    /** A Portuguese name, as the translation sync writes it (PRD §3.5). */
    private fun translate(name: String, printedName: String, printedText: String? = null) {
        em.createNativeQuery(
            "INSERT INTO card_translations (oracle_id, lang, printed_name, printed_text) SELECT oracle_id, 'pt', ?1, ?3 FROM cached_cards WHERE name = ?2",
        ).setParameter(1, printedName).setParameter(2, name).setParameter(3, printedText).executeUpdate()
    }

    // ─── name ───────────────────────────────────────────────

    @Test
    fun `finds names despite typos, best match first`() {
        assertThat(names(SearchCriteria.of(q = "lightnin bolt"))).first().isEqualTo("Lightning Bolt")
        assertThat(names(SearchCriteria.of(q = "counterspel"))).containsExactly("Counterspell")
    }

    // ─── oracle text / type line ────────────────────────────

    @Test
    fun `requires every oracle text term, with quoted phrases kept together`() {
        assertThat(names(SearchCriteria.of(text = "damage"))).containsExactly("Fire // Ice", "Lightning Bolt")
        assertThat(names(SearchCriteria.of(text = "draw card"))).containsExactly("Fire // Ice", "Kenrith, the Returned King")
        assertThat(names(SearchCriteria.of(text = "\"3 damage\""))).containsExactly("Lightning Bolt")
        assertThat(names(SearchCriteria.of(text = "flying"))) // text on the back face of a transform card
            .contains("Delver of Secrets // Insectile Aberration")
    }

    @Test
    fun `finds the Portuguese printed text too, without accents`() {
        assertThat(names(SearchCriteria.of(text = "pontos de dano"))).containsExactly("Lightning Bolt")
        assertThat(names(SearchCriteria.of(text = "magica alvo"))).containsExactly("Counterspell")
        assertThat(names(SearchCriteria.of(text = "MÁGICA"))).containsExactly("Counterspell")
        assertThat(names(SearchCriteria.of(text = "\"3 pontos\" alvo"))).containsExactly("Lightning Bolt")
        // English still works the same, and the two languages do not mix in one search
        assertThat(names(SearchCriteria.of(text = "damage"))).containsExactly("Fire // Ice", "Lightning Bolt")
        assertThat(names(SearchCriteria.of(text = "damage dano"))).isEmpty()
    }

    @Test
    fun `Portuguese text combines with the other filters`() {
        assertThat(names(SearchCriteria.of(text = "alvo", colors = listOf("R")))).containsExactly("Lightning Bolt")
        assertThat(names(SearchCriteria.of(text = "alvo", type = "instant"))).containsExactly("Counterspell", "Lightning Bolt")
    }

    @Test
    fun `treats LIKE wildcards in text literally`() {
        assertThat(names(SearchCriteria.of(text = "100%"))).isEmpty()
        assertThat(names(SearchCriteria.of(text = "_"))).isEmpty()
        assertThat(names(SearchCriteria.of(text = "r_io"))).isEmpty() // not "Raio" in the Portuguese text either
    }

    @Test
    fun `filters by every type line term`() {
        assertThat(names(SearchCriteria.of(type = "legendary creature")))
            .containsExactly("Atraxa, Praetors' Voice", "Kenrith, the Returned King")
        assertThat(names(SearchCriteria.of(type = "instant"))).containsExactly("Counterspell", "Fire // Ice", "Lightning Bolt")
    }

    // ─── colors ─────────────────────────────────────────────

    @Test
    fun `colors default to at least the given colors`() {
        assertThat(names(SearchCriteria.of(colors = listOf("U")))).containsExactly(
            "Atraxa, Praetors' Voice", "Counterspell", "Delver of Secrets // Insectile Aberration", "Fire // Ice",
        )
    }

    @Test
    fun `colors can match exactly or at most`() {
        assertThat(names(SearchCriteria.of(colors = listOf("U"), colorMatch = "exact")))
            .containsExactly("Counterspell", "Delver of Secrets // Insectile Aberration")
        assertThat(names(SearchCriteria.of(colors = listOf("U,R"), colorMatch = "at_most"))).containsExactly(
            "Counterspell", "Delver of Secrets // Insectile Aberration", "Fire // Ice", "Gleemax", "Lightning Bolt", "Sol Ring",
        )
    }

    @Test
    fun `C finds colorless cards`() {
        assertThat(names(SearchCriteria.of(colors = listOf("C")))).containsExactly("Gleemax", "Sol Ring")
    }

    @Test
    fun `color identity defaults to at most — what fits a Commander deck`() {
        // Kenrith is white but his identity is all five colors, so he does not fit a WUBG deck
        assertThat(names(SearchCriteria.of(identity = listOf("WUBG")))).containsExactly(
            "Atraxa, Praetors' Voice", "Counterspell", "Delver of Secrets // Insectile Aberration", "Gleemax",
            "Llanowar Elves", "Sol Ring",
        )
        assertThat(names(SearchCriteria.of(colors = listOf("W")))).contains("Kenrith, the Returned King")
    }

    // ─── mana value / rarity / legality ─────────────────────

    @Test
    fun `filters by mana value range`() {
        assertThat(names(SearchCriteria.of(cmcMin = BigDecimal(2), cmcMax = BigDecimal(4))))
            .containsExactly("Atraxa, Praetors' Voice", "Counterspell", "Fire // Ice")
        assertThat(names(SearchCriteria.of(cmcMin = BigDecimal(6)))).containsExactly("Gleemax")
    }

    @Test
    fun `filters by one or more rarities`() {
        assertThat(names(SearchCriteria.of(rarity = listOf("mythic"))))
            .containsExactly("Atraxa, Praetors' Voice", "Kenrith, the Returned King")
        assertThat(names(SearchCriteria.of(rarity = listOf("rare", "mythic")))).hasSize(3)
    }

    @Test
    fun `filters by format legality, legal by default`() {
        assertThat(names(SearchCriteria.of(format = "pauper")))
            .containsExactly("Counterspell", "Delver of Secrets // Insectile Aberration", "Llanowar Elves")
        assertThat(names(SearchCriteria.of(format = "vintage", legality = "restricted"))).containsExactly("Sol Ring")
        assertThat(names(SearchCriteria.of(format = "legacy", legality = "banned"))).containsExactly("Sol Ring")
        assertThat(names(SearchCriteria.of(format = "commander"))).hasSize(7).doesNotContain("Gleemax")
    }

    @Test
    fun `combines filters`() {
        val criteria = SearchCriteria.of(
            text = "target", identity = listOf("UR"), format = "commander", cmcMax = BigDecimal(3), type = "instant",
        )
        assertThat(names(criteria)).containsExactly("Counterspell", "Lightning Bolt")
        assertThat(names(SearchCriteria.of(q = "bolt", format = "pauper"))).isEmpty()
    }

    // ─── sort / pagination ──────────────────────────────────

    @Test
    fun `sorts by price, mana value or release date, nulls last`() {
        assertThat(names(SearchCriteria.of(sort = "price", dir = "desc")))
            .startsWith("Atraxa, Praetors' Voice", "Sol Ring", "Lightning Bolt")
            .endsWith("Delver of Secrets // Insectile Aberration", "Gleemax")
        assertThat(names(SearchCriteria.of(sort = "price")))
            .startsWith("Fire // Ice", "Llanowar Elves")
            .endsWith("Delver of Secrets // Insectile Aberration", "Gleemax")
        assertThat(names(SearchCriteria.of(sort = "cmc", dir = "desc"))).startsWith("Gleemax", "Kenrith, the Returned King")
        assertThat(names(SearchCriteria.of(sort = "released", dir = "desc")))
            .startsWith("Kenrith, the Returned King", "Atraxa, Praetors' Voice").endsWith("Gleemax")
        assertThat(names(SearchCriteria.of(sort = "name", dir = "desc"))).first().isEqualTo("Sol Ring")
    }

    @Test
    fun `pages through results with the total count`() {
        val page = service.search(SearchCriteria.of(), page = 1, size = 4)

        assertThat(page.totalElements).isEqualTo(9)
        assertThat(page.totalPages).isEqualTo(3)
        assertThat(page.content.map { it.name })
            .containsExactly("Gleemax", "Kenrith, the Returned King", "Lightning Bolt", "Llanowar Elves")
        assertThat(service.search(SearchCriteria.of(), page = 5, size = 4).let { it.content to it.totalElements })
            .isEqualTo(emptyList<Any>() to 9L)
    }

    @Test
    fun `returns the summary fields`() {
        val bolt = service.search(SearchCriteria.of(q = "Lightning Bolt"), size = 1).content.single()

        assertThat(bolt.manaCost).isEqualTo("{R}")
        assertThat(bolt.typeLine).isEqualTo("Instant")
        assertThat(bolt.cmc).isEqualByComparingTo("1")
        assertThat(bolt.colors).containsExactly("R")
        assertThat(bolt.rarity).isEqualTo("common")
        assertThat(bolt.releasedAt).isEqualTo(LocalDate.of(1993, 8, 5))
        assertThat(bolt.priceUsd).isEqualByComparingTo("1.50")
        assertThat(bolt.artist).isEqualTo("Test Artist")
        assertThat(bolt.imageUrl).endsWith("lightning-bolt.jpg")
    }

    @Test
    fun `rejects invalid paging`() {
        assertThatThrownBy { service.search(SearchCriteria.of(), page = -1) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { service.search(SearchCriteria.of(), size = 0) }.isInstanceOf(IllegalArgumentException::class.java)
        assertThatThrownBy { service.search(SearchCriteria.of(), size = 101) }.isInstanceOf(IllegalArgumentException::class.java)
    }

    // ─── autocomplete ───────────────────────────────────────

    @Test
    fun `autocomplete lists prefix matches first, then fuzzy ones, without duplicates`() {
        assertThat(service.autocomplete("light").map { it.name }).containsExactly("Lightning Bolt")
        assertThat(service.autocomplete("bolt").map { it.name }).containsExactly("Lightning Bolt") // only fuzzy
        assertThat(service.autocomplete("Lightning Bolt").map { it.name }).containsExactly("Lightning Bolt")
        assertThat(service.autocomplete("counterspel").map { it.name }).containsExactly("Counterspell")
        assertThat(service.autocomplete("light").single().id).isEqualTo("id-lightning-bolt")
    }

    @Test
    fun `autocomplete respects the limit and ignores blank input`() {
        assertThat(service.autocomplete("  ")).isEmpty()
        assertThat(service.autocomplete("l", limit = 2).map { it.name }).containsExactly("Lightning Bolt", "Llanowar Elves")
        assertThatThrownBy { service.autocomplete("l", limit = 0) }.isInstanceOf(IllegalArgumentException::class.java)
    }

    @Test
    fun `autocomplete prefixes treat LIKE wildcards in the input literally`() {
        assertThat(repository.suggestByPrefix("lightning", 10).map { it.name }).containsExactly("Lightning Bolt")
        assertThat(repository.suggestByPrefix("light%", 10)).isEmpty()
        assertThat(repository.suggestByPrefix("_ightning", 10)).isEmpty()
        assertThat(repository.suggestByPrefix("r_io", 10)).isEmpty() // not "Raio" either
        assertThat(service.autocomplete("%")).isEmpty()
    }

    // ─── Portuguese names (PRD §3.5) ────────────────────────

    @Test
    fun `finds a card by its Portuguese name, without accents`() {
        assertThat(names(SearchCriteria.of(q = "raio"))).first().isEqualTo("Lightning Bolt")
        assertThat(names(SearchCriteria.of(q = "contramagica"))).containsExactly("Counterspell")
        assertThat(names(SearchCriteria.of(q = "Contramágica"))).containsExactly("Counterspell")
        assertThat(names(SearchCriteria.of(q = "contramagika"))).containsExactly("Counterspell") // typo
    }

    @Test
    fun `search results carry the Portuguese name, or null`() {
        val results = service.search(SearchCriteria.of(type = "instant")).content.associate { it.name to it.printedName }

        assertThat(results).containsEntry("Lightning Bolt", "Raio").containsEntry("Fire // Ice", null)
    }

    @Test
    fun `combines a Portuguese name with filters and other sorts`() {
        assertThat(names(SearchCriteria.of(q = "elfos", colors = listOf("G")))).containsExactly("Llanowar Elves")
        assertThat(names(SearchCriteria.of(q = "elfos", colors = listOf("U")))).isEmpty()
        assertThat(names(SearchCriteria.of(q = "raio", sort = "price"))).contains("Lightning Bolt")
    }

    @Test
    fun `autocomplete matches Portuguese prefixes and says which name matched`() {
        val raio = service.autocomplete("rai").single()
        assertThat(raio.name).isEqualTo("Lightning Bolt")
        assertThat(raio.printedName).isEqualTo("Raio")
        assertThat(raio.matchedLang).isEqualTo("pt")

        assertThat(service.autocomplete("contram").map { it.name to it.matchedLang }).containsExactly("Counterspell" to "pt")
        assertThat(service.autocomplete("light").map { it.name to it.matchedLang }).containsExactly("Lightning Bolt" to "en")
    }

    @Test
    fun `autocomplete lists a card once when both names match`() {
        // "Llanowar" starts the English name and is a word of the Portuguese one
        assertThat(service.autocomplete("llanowar").map { it.name to it.matchedLang }).containsExactly("Llanowar Elves" to "en")
    }

    @Test
    fun `autocomplete falls back to fuzzy Portuguese matches`() {
        assertThat(service.autocomplete("contramagika").map { it.name to it.matchedLang }).containsExactly("Counterspell" to "pt")
        assertThat(service.autocomplete("elfo").map { it.name to it.matchedLang }).containsExactly("Llanowar Elves" to "pt")
    }

    private fun names(criteria: SearchCriteria): List<String> = service.search(criteria, size = 100).content.map { it.name }

    private fun legal(vararg formats: String) = formats.associateWith { "legal" }

    private fun card(
        name: String, manaCost: String, cmc: Int, typeLine: String, text: String, colors: String, identity: String,
        rarity: String, legalities: Map<String, String>, price: String?, released: String?,
    ): CachedCard {
        val slug = name.lowercase().replace(Regex("[^a-z0-9]+"), "-").trim('-')
        return CachedCard(
            id = "id-$slug", oracleId = "oracle-$slug", name = name, manaCost = manaCost, cmc = BigDecimal(cmc),
            typeLine = typeLine, oracleText = text, colors = colors.map(Char::toString),
            colorIdentity = identity.map(Char::toString), rarity = rarity, setCode = "tst",
            releasedAt = released?.let(LocalDate::parse), imageUrl = "https://img.test/$slug.jpg", artist = "Test Artist",
            priceUsd = price?.let(::BigDecimal), legalities = legalities,
        )
    }
}
