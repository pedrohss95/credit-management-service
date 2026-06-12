package com.creditmanagement.service.impl

import com.creditmanagement.config.CreditProperties
import com.creditmanagement.domain.TransactionStatus
import com.creditmanagement.repository.TransactionRepository
import com.creditmanagement.service.ReconciliationResult
import com.creditmanagement.service.ReconciliationService
import com.creditmanagement.service.TransactionProcessor
import java.time.Instant
import org.slf4j.LoggerFactory
import org.springframework.data.domain.PageRequest
import org.springframework.stereotype.Service

@Service
class ReconciliationServiceImpl(
    private val transactionRepository: TransactionRepository,
    private val processor: TransactionProcessor,
    private val properties: CreditProperties,
) : ReconciliationService {

    private val log = LoggerFactory.getLogger(javaClass)

    // Intentionally NOT @Transactional: each transaction is processed in its own transaction, so one
    // failure can't roll back the progress made on the others.
    override fun reconcilePending(): ReconciliationResult {
        val cutoff = Instant.now().minusSeconds(properties.reconciliation.pendingForSeconds)
        val candidates =
            transactionRepository.findByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(
                TransactionStatus.PENDING,
                cutoff,
                PageRequest.of(0, properties.reconciliation.batchSize),
            )

        if (candidates.isEmpty()) {
            return ReconciliationResult(0, 0, 0, 0)
        }

        var completed = 0
        var failed = 0
        var stillPending = 0
        for (candidate in candidates) {
            try {
                when (processor.process(candidate.id).status) {
                    TransactionStatus.COMPLETED -> completed++
                    TransactionStatus.FAILED -> failed++
                    TransactionStatus.PENDING -> stillPending++
                }
            } catch (ex: Exception) {
                // Don't let one bad transaction abort the batch; it will be retried next run.
                stillPending++
                log.warn("Reconciliation could not resolve transaction {}", candidate.id, ex)
            }
        }

        val result = ReconciliationResult(candidates.size, completed, failed, stillPending)
        log.info(
            "Reconciliation run: scanned={}, completed={}, failed={}, stillPending={}",
            result.scanned,
            result.completed,
            result.failed,
            result.stillPending,
        )
        return result
    }
}
