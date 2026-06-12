package com.creditmanagement.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/**
 * A partner and its credit balance.
 *
 * The balance is stored (rather than derived from the transaction log) so that reads are O(1) and
 * cheap to cache. Concurrent balance mutation is handled at the persistence layer with atomic,
 * conditional `UPDATE`s (see the repository); the [version] field provides optimistic locking for
 * any non-atomic write path.
 */
@Entity
@Table(name = "partners")
class Partner(
    @Id
    @Column(nullable = false, updatable = false)
    val id: UUID,

    @Column(nullable = false)
    var name: String,

    @Column(nullable = false)
    var balance: BigDecimal,

    @Version
    @Column(nullable = false)
    var version: Long = 0,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),
) {
    companion object {
        fun create(name: String): Partner =
            Partner(id = UUID.randomUUID(), name = name, balance = BigDecimal.ZERO)
    }
}
