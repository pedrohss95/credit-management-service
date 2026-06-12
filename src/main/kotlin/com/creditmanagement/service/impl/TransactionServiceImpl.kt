package com.creditmanagement.service.impl

import com.creditmanagement.domain.Transaction
import com.creditmanagement.domain.TransactionStatus
import com.creditmanagement.domain.TransactionType
import com.creditmanagement.domain.exception.InsufficientBalanceException
import com.creditmanagement.domain.exception.TransactionNotFoundException
import com.creditmanagement.repository.TransactionRepository
import com.creditmanagement.service.PartnerService
import com.creditmanagement.service.TransactionCommand
import com.creditmanagement.service.TransactionProcessor
import com.creditmanagement.service.TransactionService
import java.util.UUID
import org.springframework.dao.DataIntegrityViolationException
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

/**
 * Orchestrates transaction creation. Note the absence of a class-level transaction: the PENDING row
 * is committed in its own transaction *before* processing runs in a separate one. That separation is
 * what lets a transaction survive as PENDING if processing is interrupted — exactly the case the
 * reconciliation job exists to handle.
 */
@Service
class TransactionServiceImpl(
    private val transactionRepository: TransactionRepository,
    private val partnerService: PartnerService,
    private val processor: TransactionProcessor,
) : TransactionService {

    override fun credit(command: TransactionCommand): Transaction =
        createAndProcess(command, TransactionType.CREDIT)

    override fun debit(command: TransactionCommand): Transaction {
        val transaction = createAndProcess(command, TransactionType.DEBIT)
        // A settled-as-FAILED debit means the balance was insufficient (the partner is known to
        // exist). Surface it as a clear error while keeping the FAILED record for audit/history.
        if (transaction.status == TransactionStatus.FAILED) {
            throw InsufficientBalanceException(
                command.partnerId,
                command.amount,
                partnerService.getBalance(command.partnerId),
            )
        }
        return transaction
    }

    @Transactional(readOnly = true)
    override fun getTransaction(transactionId: UUID): Transaction =
        transactionRepository.findById(transactionId)
            .orElseThrow { TransactionNotFoundException(transactionId) }

    @Transactional(readOnly = true)
    override fun getHistory(
        partnerId: UUID,
        status: TransactionStatus?,
        pageable: Pageable,
    ): Page<Transaction> {
        // Ensure the partner exists so an unknown id yields 404, not an empty page.
        partnerService.getPartner(partnerId)
        return if (status == null) {
            transactionRepository.findByPartnerIdOrderByCreatedAtDesc(partnerId, pageable)
        } else {
            transactionRepository.findByPartnerIdAndStatusOrderByCreatedAtDesc(partnerId, status, pageable)
        }
    }

    private fun createAndProcess(command: TransactionCommand, type: TransactionType): Transaction {
        // Validate the partner up front (throws if missing).
        partnerService.getPartner(command.partnerId)

        // Idempotent replay: a known key always returns the original transaction.
        transactionRepository.findByIdempotencyKey(command.idempotencyKey)?.let { return it }

        val pending =
            try {
                transactionRepository.save(
                    Transaction.create(
                        partnerId = command.partnerId,
                        type = type,
                        amount = command.amount,
                        reason = command.reason,
                        idempotencyKey = command.idempotencyKey,
                    ),
                )
            } catch (ex: DataIntegrityViolationException) {
                // A concurrent request with the same key won the unique-constraint race.
                return transactionRepository.findByIdempotencyKey(command.idempotencyKey) ?: throw ex
            }

        return processor.process(pending.id)
    }
}
