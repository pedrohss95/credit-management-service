package com.creditmanagement.repository

import com.creditmanagement.domain.Transaction
import com.creditmanagement.domain.TransactionStatus
import jakarta.persistence.LockModeType
import java.time.Instant
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface TransactionRepository : JpaRepository<Transaction, UUID> {

    /** Idempotency lookup: returns the existing transaction for a key, if any. */
    fun findByIdempotencyKey(idempotencyKey: String): Transaction?

    /**
     * Loads a transaction under a pessimistic write lock. Processing acquires this lock and re-checks
     * the status, so a transaction can never be applied twice even if the normal path and the
     * reconciliation job race for the same row.
     */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT t FROM Transaction t WHERE t.id = :id")
    fun findByIdForUpdate(@Param("id") id: UUID): Transaction?

    /** Transaction history for a partner, most recent first. */
    fun findByPartnerIdOrderByCreatedAtDesc(partnerId: UUID, pageable: Pageable): Page<Transaction>

    /** Same as above, filtered by status. */
    fun findByPartnerIdAndStatusOrderByCreatedAtDesc(
        partnerId: UUID,
        status: TransactionStatus,
        pageable: Pageable,
    ): Page<Transaction>

    /**
     * Reconciliation candidates: transactions stuck in a non-terminal state past the given cutoff.
     * Ordered oldest-first so the longest-pending work is resolved first.
     */
    fun findByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(
        status: TransactionStatus,
        cutoff: Instant,
        pageable: Pageable,
    ): List<Transaction>

    fun countByStatus(status: TransactionStatus): Long
}
