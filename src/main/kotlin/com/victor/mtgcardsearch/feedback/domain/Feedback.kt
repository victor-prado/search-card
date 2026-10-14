package com.victor.mtgcardsearch.feedback.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.GeneratedValue
import jakarta.persistence.GenerationType
import jakarta.persistence.Id
import jakarta.persistence.Table
import java.time.Instant

/**
 * What someone wrote in the "Dar feedback" dialog. No account, IP or contact: only the two answers
 * (at least one of them) and, optionally, a name for the thanks on the "Sobre" page.
 */
@Entity
@Table(name = "feedback")
class Feedback(
    /** "Para que você usaria o Mana Bem?" */
    var usage: String?,

    /** "Diga o que quiser" */
    var message: String?,

    /** Optional; shown on the "Sobre" page only once [thanksApproved] (set by hand, task 32). */
    @Column(length = 60)
    var name: String?,

    @Column(nullable = false)
    var createdAt: Instant,
) {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    var id: Long? = null

    @Column(nullable = false)
    var thanksApproved: Boolean = false

    override fun toString(): String = "Feedback(id=$id, createdAt=$createdAt)"
}
