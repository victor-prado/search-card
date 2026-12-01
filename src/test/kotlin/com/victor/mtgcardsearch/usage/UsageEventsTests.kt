package com.victor.mtgcardsearch.usage

import com.victor.mtgcardsearch.usage.service.UsageRecorder
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class UsageEventsTests {

    @Test
    fun `keeps an event on the list, with its properties sorted`() {
        assertThat(UsageEvents.canonicalProps("search_outcome", mapOf("position" to "2-5", "outcome" to "clicked", "mode" to "name")))
            .isEqualTo("mode=name;outcome=clicked;position=2-5")
        assertThat(UsageEvents.canonicalProps("search_time", mapOf("duration" to "<0.5s"))).isEqualTo("duration=<0.5s")
        assertThat(UsageEvents.canonicalProps("detail_lang_pt", emptyMap())).isEqualTo("")
        assertThat(UsageEvents.canonicalProps("price_link", emptyMap())).isEqualTo("")
        assertThat(UsageEvents.canonicalProps("rulings_more", emptyMap())).isEqualTo("")
        assertThat(UsageEvents.canonicalProps("advanced_filters_open", emptyMap())).isEqualTo("")
        assertThat(UsageEvents.canonicalProps("advanced_filters_open", mapOf("from" to "home"))).isEqualTo("from=home")
        assertThat(UsageEvents.canonicalProps("advanced_filters_open", mapOf("from" to "card"))).isEqualTo("from=card")
        assertThat(UsageEvents.canonicalProps("printings_open", emptyMap())).isEqualTo("")
        assertThat(UsageEvents.canonicalProps("printing_select", mapOf("sort" to "cheapest", "position" to "21+", "pt_only" to "true")))
            .isEqualTo("position=21+;pt_only=true;sort=cheapest")
        assertThat(UsageEvents.canonicalProps("tournament_section_view", mapOf("format" to "pauper"))).isEqualTo("format=pauper")
        assertThat(UsageEvents.canonicalProps("deck_open", mapOf("from" to "card"))).isEqualTo("from=card")
        assertThat(UsageEvents.canonicalProps("api_error", mapOf("endpoint" to "deck", "kind" to "5xx"))).isEqualTo("endpoint=deck;kind=5xx")
    }

    @Test
    fun `every property is optional`() {
        assertThat(UsageEvents.canonicalProps("search_outcome", mapOf("outcome" to "abandoned"))).isEqualTo("outcome=abandoned")
    }

    @Test
    fun `drops unknown events, properties and values`() {
        assertThat(UsageEvents.canonicalProps("page_view", emptyMap())).isNull()
        assertThat(UsageEvents.canonicalProps("search_outcome", mapOf("outcome" to "clicked", "query" to "bolt"))).isNull()
        assertThat(UsageEvents.canonicalProps("search_outcome", mapOf("outcome" to "bought"))).isNull()
        assertThat(UsageEvents.canonicalProps("detail_lang_pt", mapOf("card" to "bolt"))).isNull()
        assertThat(UsageEvents.canonicalProps("advanced_filters_open", mapOf("from" to "results"))).isNull()
        assertThat(UsageEvents.canonicalProps("printing_select", mapOf("position" to "3"))).isNull()
    }

    @Test
    fun `normalizes search terms without accents, case or extra spaces`() {
        assertThat(UsageRecorder.normalize("  Contramágica   ARCANA ")).isEqualTo("contramagica arcana")
        assertThat(UsageRecorder.normalize("Ç\tñ")).isEqualTo("c n")
        assertThat(UsageRecorder.normalize(null)).isEmpty()
        assertThat(UsageRecorder.normalize("a".repeat(150))).hasSize(UsageRecorder.MAX_TERM)
    }
}
