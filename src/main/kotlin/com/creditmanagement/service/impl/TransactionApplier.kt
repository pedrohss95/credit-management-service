package com.creditmanagement.service.impl

import com.creditmanagement.config.CacheNames
import com.creditmanagement.config.CreditProperties
import com.creditmanagement.domain.Transaction
import com.creditmanagement.domain.TransactionStatus
import com.creditmanagement.domain.TransactionType
import com.creditmanagement.domain.exception.TransactionNotFoundException
import com.creditmanagement.notification.TransactionProcessedEvent
import com.creditmanagement.repository.PartnerRepository
import com.creditmanagement.repository.TransactionRepository
import java.time.Instant
import java.util.UUID
import org.springframework.cache.CacheManager
import org.springframework.context.ApplicationEventPublisher
import org.springframework.stereotype.Component
import org.springframework.transaction.annotation.Transactional

/**
 * Applies a single transaction's balance movement, atomically and exactly once.
 *
 * Concurrency safety comes from two layers working together:
 *  1. the transaction row is locked with `SELECT ... FOR UPDATE` and its status re-checked, so the
 *     normal path and the reconciliation job can never both apply the same transaction;
 *  2. the balance itself is moved with an atomic, conditional `UPDATE`, so debits can never drive a
 *     balance negative regardless of how many run concurrently.
 *
 * The method is idempotent: calling it on an already-terminal transaction is a no-op that simply
 * returns it, which is what makes retries and reconciliation safe.
 */
@Component
class TransactionApplier(
    private val transactionRepository: TransactionRepository,
    private val partnerRepository: PartnerRepository,
    private val cacheManager: CacheManager,
    private val eventPublisher: ApplicationEventPublisher,
    private val properties: CreditProperties,
) {

    @Transactional
    fun apply(transactionId: UUID): Transaction {
        val transaction =
            transactionRepository.findByIdForUpdate(transactionId)
                ?: throw TransactionNotFoundException(transactionId)

        // Idempotency guard: never apply a transaction that has already settled.
        if (transaction.status.isTerminal()) {
            return transaction
        }

        when (transaction.type) {
            TransactionType.CREDIT -> applyCredit(transaction)
            TransactionType.DEBIT -> applyDebit(transaction)
        }

        val saved = transactionRepository.save(transaction)
        evictBalanceCache(saved.partnerId)

        if (saved.status == TransactionStatus.COMPLETED && isSignificant(saved)) {
            // Registered now, dispatched only after this transaction commits (see the listener).
            eventPublisher.publishEvent(
                TransactionProcessedEvent(
                    transactionId = saved.id,
                    partnerId = saved.partnerId,
                    type = saved.type,
                    amount = saved.amount,
                    occurredAt = Instant.now(),
                ),
            )
        }
        return saved
    }

    private fun applyCredit(transaction: Transaction) {
        val rows = partnerRepository.addBalance(transaction.partnerId, transaction.amount)
        if (rows == 0) {
            transaction.markFailed("Partner not found")
        } else {
            transaction.markCompleted()
        }
    }

    private fun applyDebit(transaction: Transaction) {
        val rows = partnerRepository.debitBalance(transaction.partnerId, transaction.amount)
        if (rows == 0) {
            // Either the partner is gone or the balance is insufficient; both settle as FAILED.
            transaction.markFailed("Insufficient balance")
        } else {
            transaction.markCompleted()
        }
    }

    private fun isSignificant(transaction: Transaction): Boolean =
        transaction.amount >= properties.notification.significantAmountThreshold

    private fun evictBalanceCache(partnerId: UUID) {
        cacheManager.getCache(CacheNames.PARTNER_BALANCE)?.evict(partnerId)
    }
}
