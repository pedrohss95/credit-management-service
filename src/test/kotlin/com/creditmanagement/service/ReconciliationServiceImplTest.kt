package com.creditmanagement.service

import com.creditmanagement.config.CreditProperties
import com.creditmanagement.domain.Transaction
import com.creditmanagement.domain.TransactionStatus
import com.creditmanagement.domain.TransactionType
import com.creditmanagement.repository.TransactionRepository
import com.creditmanagement.service.impl.ReconciliationServiceImpl
import io.mockk.every
import io.mockk.mockk
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class ReconciliationServiceImplTest {

    private val transactionRepository = mockk<TransactionRepository>()
    private val processor = mockk<TransactionProcessor>()
    private val properties = CreditProperties()

    private val service = ReconciliationServiceImpl(transactionRepository, processor, properties)

    private fun pending(type: TransactionType) =
        Transaction.create(UUID.randomUUID(), type, BigDecimal("100.00"), "r", UUID.randomUUID().toString())

    @Test
    fun `resolves pending transactions and aggregates the outcome`() {
        val toComplete = pending(TransactionType.CREDIT)
        val toFail = pending(TransactionType.DEBIT)
        every {
            transactionRepository.findByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(
                eq(TransactionStatus.PENDING), any<Instant>(), any(),
            )
        } returns listOf(toComplete, toFail)
        every { processor.process(toComplete.id) } returns
            pending(TransactionType.CREDIT).apply { markCompleted() }
        every { processor.process(toFail.id) } returns
            pending(TransactionType.DEBIT).apply { markFailed("Insufficient balance") }

        val result = service.reconcilePending()

        assertThat(result.scanned).isEqualTo(2)
        assertThat(result.completed).isEqualTo(1)
        assertThat(result.failed).isEqualTo(1)
        assertThat(result.stillPending).isEqualTo(0)
    }

    @Test
    fun `no pending transactions yields an empty result`() {
        every {
            transactionRepository.findByStatusAndCreatedAtBeforeOrderByCreatedAtAsc(
                any(), any<Instant>(), any(),
            )
        } returns emptyList()

        val result = service.reconcilePending()

        assertThat(result.scanned).isEqualTo(0)
    }
}
