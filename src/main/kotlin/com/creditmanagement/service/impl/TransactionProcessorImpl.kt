package com.creditmanagement.service.impl

import com.creditmanagement.domain.Transaction
import com.creditmanagement.domain.exception.TransactionNotFoundException
import com.creditmanagement.repository.TransactionRepository
import com.creditmanagement.service.TransactionProcessor
import java.util.UUID
import org.slf4j.LoggerFactory
import org.springframework.dao.TransientDataAccessException
import org.springframework.orm.ObjectOptimisticLockingFailureException
import org.springframework.retry.annotation.Backoff
import org.springframework.retry.annotation.Recover
import org.springframework.retry.annotation.Retryable
import org.springframework.stereotype.Service

/**
 * Retry wrapper around [TransactionApplier]. Keeping the retry concern here — in a separate bean from
 * the `@Transactional` applier — guarantees each retry runs in a *fresh* transaction (the retry
 * advice sits outside the transaction advice), which is exactly what we want for lock/serialization
 * conflicts.
 */
@Service
class TransactionProcessorImpl(
    private val applier: TransactionApplier,
    private val transactionRepository: TransactionRepository,
) : TransactionProcessor {

    private val log = LoggerFactory.getLogger(javaClass)

    @Retryable(
        retryFor = [TransientDataAccessException::class, ObjectOptimisticLockingFailureException::class],
        maxAttempts = 3,
        backoff = Backoff(delay = 100, multiplier = 2.0),
    )
    override fun process(transactionId: UUID): Transaction = applier.apply(transactionId)

    /**
     * Fallback once retries are exhausted: leave the transaction PENDING (the failed attempts rolled
     * back) so the reconciliation job resolves it later, and return its current state.
     */
    @Recover
    fun recover(ex: Exception, transactionId: UUID): Transaction {
        log.warn("Processing of transaction {} failed after retries; left for reconciliation", transactionId, ex)
        return transactionRepository.findById(transactionId)
            .orElseThrow { TransactionNotFoundException(transactionId) }
    }
}
