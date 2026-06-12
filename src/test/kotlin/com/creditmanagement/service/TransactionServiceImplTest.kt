package com.creditmanagement.service

import com.creditmanagement.domain.Partner
import com.creditmanagement.domain.Transaction
import com.creditmanagement.domain.TransactionType
import com.creditmanagement.domain.exception.InsufficientBalanceException
import com.creditmanagement.repository.TransactionRepository
import com.creditmanagement.service.impl.TransactionServiceImpl
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.math.BigDecimal
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.assertj.core.api.Assertions.assertThatThrownBy
import org.junit.jupiter.api.Test
import org.springframework.dao.DataIntegrityViolationException

class TransactionServiceImplTest {

    private val transactionRepository = mockk<TransactionRepository>()
    private val partnerService = mockk<PartnerService>()
    private val processor = mockk<TransactionProcessor>()

    private val service = TransactionServiceImpl(transactionRepository, partnerService, processor)

    private val partnerId = UUID.randomUUID()
    private val key = "idem-123"

    private fun command(amount: String = "100.00") =
        TransactionCommand(partnerId, BigDecimal(amount), "reason", key)

    @Test
    fun `credit validates partner, persists pending and processes`() {
        every { partnerService.getPartner(partnerId) } returns Partner.create("Acme")
        every { transactionRepository.findByIdempotencyKey(key) } returns null
        every { transactionRepository.save(any()) } answers { firstArg() }
        val completed =
            Transaction.create(partnerId, TransactionType.CREDIT, BigDecimal("100.00"), "reason", key)
                .apply { markCompleted() }
        every { processor.process(any()) } returns completed

        val result = service.credit(command())

        assertThat(result).isSameAs(completed)
        verify(exactly = 1) { transactionRepository.save(any()) }
        verify(exactly = 1) { processor.process(any()) }
    }

    @Test
    fun `idempotent replay returns the existing transaction without reprocessing`() {
        val existing =
            Transaction.create(partnerId, TransactionType.CREDIT, BigDecimal("100.00"), "reason", key)
        every { partnerService.getPartner(partnerId) } returns Partner.create("Acme")
        every { transactionRepository.findByIdempotencyKey(key) } returns existing

        val result = service.credit(command())

        assertThat(result).isSameAs(existing)
        verify(exactly = 0) { transactionRepository.save(any()) }
        verify(exactly = 0) { processor.process(any()) }
    }

    @Test
    fun `concurrent duplicate key returns the winner's transaction`() {
        val winner =
            Transaction.create(partnerId, TransactionType.CREDIT, BigDecimal("100.00"), "reason", key)
        every { partnerService.getPartner(partnerId) } returns Partner.create("Acme")
        // First lookup finds nothing; after the unique-constraint violation, the second finds the winner.
        every { transactionRepository.findByIdempotencyKey(key) } returnsMany listOf(null, winner)
        every { transactionRepository.save(any()) } throws DataIntegrityViolationException("dup key")

        val result = service.credit(command())

        assertThat(result).isSameAs(winner)
        verify(exactly = 0) { processor.process(any()) }
    }

    @Test
    fun `debit that settles as FAILED raises insufficient balance`() {
        every { partnerService.getPartner(partnerId) } returns Partner.create("Acme")
        every { transactionRepository.findByIdempotencyKey(key) } returns null
        every { transactionRepository.save(any()) } answers { firstArg() }
        val failed =
            Transaction.create(partnerId, TransactionType.DEBIT, BigDecimal("100.00"), "reason", key)
                .apply { markFailed("Insufficient balance") }
        every { processor.process(any()) } returns failed
        every { partnerService.getBalance(partnerId) } returns BigDecimal("10.00")

        assertThatThrownBy { service.debit(command()) }
            .isInstanceOf(InsufficientBalanceException::class.java)
    }
}
