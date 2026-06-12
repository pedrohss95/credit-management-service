package com.creditmanagement.integration

import com.creditmanagement.domain.Partner
import com.creditmanagement.domain.Transaction
import com.creditmanagement.domain.TransactionStatus
import com.creditmanagement.domain.TransactionType
import com.creditmanagement.repository.PartnerRepository
import com.creditmanagement.repository.TransactionRepository
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.web.client.TestRestTemplate

/**
 * Simulates a transaction left PENDING by a communication/processing interruption and verifies the
 * reconciliation process drives it to completion and applies the balance movement.
 */
class ReconciliationIT : AbstractIntegrationTest() {

    @Autowired lateinit var rest: TestRestTemplate
    @Autowired lateinit var partnerRepository: PartnerRepository
    @Autowired lateinit var transactionRepository: TransactionRepository

    @Test
    fun `reconciliation settles a stuck pending transaction and applies its balance`() {
        val partner = partnerRepository.save(Partner.create("Recon Partner"))

        // A CREDIT that was persisted but never processed (e.g. the instance crashed), aged past the
        // reconciliation grace period.
        val stuck = transactionRepository.save(
            Transaction(
                id = UUID.randomUUID(),
                partnerId = partner.id,
                type = TransactionType.CREDIT,
                amount = BigDecimal("500.00"),
                reason = "stuck credit",
                idempotencyKey = UUID.randomUUID().toString(),
                status = TransactionStatus.PENDING,
                createdAt = Instant.now().minusSeconds(120),
                updatedAt = Instant.now().minusSeconds(120),
            ),
        )

        // Precondition: still pending, balance untouched.
        assertThat(partnerRepository.findById(partner.id).get().balance).isEqualByComparingTo("0.00")

        // Trigger reconciliation via the operations endpoint.
        val response = rest.postForEntity("/api/v1/admin/reconciliation/run", null, String::class.java)
        assertThat(response.statusCode.is2xxSuccessful).isTrue()

        // The stuck transaction is now completed and the balance reflects it.
        assertThat(transactionRepository.findById(stuck.id).get().status)
            .isEqualTo(TransactionStatus.COMPLETED)
        assertThat(partnerRepository.findById(partner.id).get().balance).isEqualByComparingTo("500.00")
    }
}
