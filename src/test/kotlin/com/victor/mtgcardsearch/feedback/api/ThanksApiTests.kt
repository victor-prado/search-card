package com.victor.mtgcardsearch.feedback.api

import com.victor.mtgcardsearch.feedback.domain.Feedback
import com.victor.mtgcardsearch.feedback.repository.FeedbackRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.context.SpringBootTest
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc
import org.springframework.http.HttpHeaders
import org.springframework.test.web.servlet.assertj.MockMvcTester
import org.springframework.transaction.annotation.Transactional
import java.time.Instant

/** GET /api/thanks: the names approved by hand, for the "Sobre" page. Rolled back after each test. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class ThanksApiTests(
    @Autowired private val mvc: MockMvcTester,
    @Autowired private val repository: FeedbackRepository,
) {
    @Test
    fun `lists only approved names, once each, in the order of the first approved feedback`() {
        feedback("Bruno", approved = true)
        feedback("Carla", approved = false) // waiting for approval
        feedback("Ana", approved = true)
        feedback(null, approved = true) // approved, but without a name
        feedback("bruno", approved = true) // the same person again, other case
        feedback("Carla", approved = true) // approved now, on a later feedback

        assertThat(mvc.get().uri("/api/thanks")).hasStatusOk()
            .hasHeader(HttpHeaders.CACHE_CONTROL, "max-age=300, public")
            .bodyJson().isStrictlyEqualTo("""["Bruno", "Ana", "Carla"]""")
    }

    @Test
    fun `nobody approved yet is an empty list`() {
        feedback("Ana", approved = false)
        assertThat(mvc.get().uri("/api/thanks")).hasStatusOk().bodyJson().isStrictlyEqualTo("[]")
    }

    private fun feedback(name: String?, approved: Boolean) {
        val f = Feedback(null, "oi", name, Instant.parse("2026-10-14T12:00:00Z"))
        f.thanksApproved = approved
        repository.saveAndFlush(f)
    }
}
