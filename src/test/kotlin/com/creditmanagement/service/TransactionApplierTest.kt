package com.creditmanagement.service

import com.creditmanagement.config.CreditProperties
import com.creditmanagement.domain.Transaction
import com.creditmanagement.domain.TransactionStatus
import com.creditmanagement.domain.TransactionType
import com.creditmanagement.notification.TransactionProcessedEvent
import com.creditmanagement.repository.PartnerRepository
import com.creditmanagement.repository.TransactionRepository
import com.creditmanagement.service.impl.TransactionApplier
import io.mockk.every
import io.mockk.mockk
import io.mockk.verify
import java.math.BigDecimal
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.cache.CacheManager
import org.springframework.context.ApplicationEventPublisher

class TransactionApplierTest {

    private val transactionRepository = mockk<TransactionRepository>()
    private val partnerRepository = mockk<PartnerRepository>(relaxed = true)
    private val cacheManager = mockk<CacheManager>(relaxed = true)
    private val eventPublisher = mockk<ApplicationEventPublisher>(relaxed = true)
    private val properties = CreditProperties()

    private val applier =
        TransactionApplier(transactionRepository, partnerRepository, cacheManager, eventPublisher, properties)

    private val partnerId = UUID.randomUUID()

    private fun transaction(type: TransactionType, amount: BigDecimal): Transaction =
        Transaction.create(partnerId, type, amount, "reason", UUID.randomUUID().toString())

    @Test
    fun `credit adds balance and completes`() {
        val tx = transaction(TransactionType.CREDIT, BigDecimal("100.00"))
        every { transactionRepository.findByIdForUpdate(tx.id) } returns tx
        every { partnerRepository.addBalance(partnerId, tx.amount) } returns 1
        every { transactionRepository.save(tx) } returns tx

        val result = applier.apply(tx.id)

        assertThat(result.status).isEqualTo(TransactionStatus.COMPLETED)
        verify { partnerRepository.addBalance(partnerId, BigDecimal("100.00")) }
    }

    @Test
    fun `significant credit publishes a notification event`() {
        val tx = transaction(TransactionType.CREDIT, BigDecimal("15000.00")) // >= default threshold 10000
        every { transactionRepository.findByIdForUpdate(tx.id) } returns tx
        every { partnerRepository.addBalance(partnerId, tx.amount) } returns 1
        every { transactionRepository.save(tx) } returns tx

        applier.apply(tx.id)

        verify(exactly = 1) { eventPublisher.publishEvent(any<TransactionProcessedEvent>()) }
    }

    @Test
    fun `small credit does not publish a notification event`() {
        val tx = transaction(TransactionType.CREDIT, BigDecimal("100.00"))
        every { transactionRepository.findByIdForUpdate(tx.id) } returns tx
        every { partnerRepository.addBalance(partnerId, tx.amount) } returns 1
        every { transactionRepository.save(tx) } returns tx

        applier.apply(tx.id)

        verify(exactly = 0) { eventPublisher.publishEvent(any<TransactionProcessedEvent>()) }
    }

    @Test
    fun `debit with sufficient balance completes`() {
        val tx = transaction(TransactionType.DEBIT, BigDecimal("100.00"))
        every { transactionRepository.findByIdForUpdate(tx.id) } returns tx
        every { partnerRepository.debitBalance(partnerId, tx.amount) } returns 1
        every { transactionRepository.save(tx) } returns tx

        val result = applier.apply(tx.id)

        assertThat(result.status).isEqualTo(TransactionStatus.COMPLETED)
    }

    @Test
    fun `debit with insufficient balance fails without publishing`() {
        val tx = transaction(TransactionType.DEBIT, BigDecimal("100.00"))
        every { transactionRepository.findByIdForUpdate(tx.id) } returns tx
        every { partnerRepository.debitBalance(partnerId, tx.amount) } returns 0 // guard rejected
        every { transactionRepository.save(tx) } returns tx

        val result = applier.apply(tx.id)

        assertThat(result.status).isEqualTo(TransactionStatus.FAILED)
        assertThat(result.failureReason).isEqualTo("Insufficient balance")
        verify(exactly = 0) { eventPublisher.publishEvent(any<TransactionProcessedEvent>()) }
    }

    @Test
    fun `already settled transaction is not reprocessed (idempotent)`() {
        val tx = transaction(TransactionType.CREDIT, BigDecimal("100.00")).apply { markCompleted() }
        every { transactionRepository.findByIdForUpdate(tx.id) } returns tx

        val result = applier.apply(tx.id)

        assertThat(result).isSameAs(tx)
        verify(exactly = 0) { partnerRepository.addBalance(any(), any()) }
        verify(exactly = 0) { transactionRepository.save(any()) }
    }
}
