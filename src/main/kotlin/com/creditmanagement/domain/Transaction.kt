package com.creditmanagement.domain

import jakarta.persistence.Column
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.Id
import jakarta.persistence.Table
import jakarta.persistence.Version
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/**
 * A single credit movement against a partner's balance.
 *
 * Each transaction carries an [idempotencyKey]: a unique constraint on this column guarantees that a
 * retried request (same key) can never create a duplicate movement. The [status] tracks processing;
 * [markCompleted]/[markFailed] are the only ways to leave the [TransactionStatus.PENDING] state,
 * keeping the lifecycle in one place.
 */
@Entity
@Table(name = "transactions")
class Transaction(
    @Id
    @Column(nullable = false, updatable = false)
    val id: UUID,

    @Column(name = "partner_id", nullable = false, updatable = false)
    val partnerId: UUID,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, updatable = false)
    val type: TransactionType,

    @Column(nullable = false, updatable = false)
    val amount: BigDecimal,

    @Column(nullable = false, updatable = false)
    val reason: String,

    @Column(name = "idempotency_key", nullable = false, updatable = false)
    val idempotencyKey: String,

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var status: TransactionStatus = TransactionStatus.PENDING,

    @Column(name = "failure_reason")
    var failureReason: String? = null,

    @Version
    @Column(nullable = false)
    var version: Long = 0,

    @Column(name = "created_at", nullable = false, updatable = false)
    val createdAt: Instant = Instant.now(),

    @Column(name = "updated_at", nullable = false)
    var updatedAt: Instant = Instant.now(),
) {
    fun markCompleted() {
        status = TransactionStatus.COMPLETED
        updatedAt = Instant.now()
    }

    fun markFailed(reason: String) {
        status = TransactionStatus.FAILED
        failureReason = reason
        updatedAt = Instant.now()
    }

    companion object {
        fun create(
            partnerId: UUID,
            type: TransactionType,
            amount: BigDecimal,
            reason: String,
            idempotencyKey: String,
        ): Transaction =
            Transaction(
                id = UUID.randomUUID(),
                partnerId = partnerId,
                type = type,
                amount = amount,
                reason = reason,
                idempotencyKey = idempotencyKey,
            )
    }
}
