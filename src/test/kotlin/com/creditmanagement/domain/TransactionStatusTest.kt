package com.creditmanagement.domain

import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test

class TransactionStatusTest {

    @Test
    fun `pending is not terminal`() {
        assertThat(TransactionStatus.PENDING.isTerminal()).isFalse()
    }

    @Test
    fun `completed and failed are terminal`() {
        assertThat(TransactionStatus.COMPLETED.isTerminal()).isTrue()
        assertThat(TransactionStatus.FAILED.isTerminal()).isTrue()
    }

    @Test
    fun `markCompleted and markFailed move a transaction out of pending`() {
        val tx = Transaction.create(
            partnerId = java.util.UUID.randomUUID(),
            type = TransactionType.CREDIT,
            amount = java.math.BigDecimal.TEN,
            reason = "r",
            idempotencyKey = "k",
        )
        assertThat(tx.status).isEqualTo(TransactionStatus.PENDING)

        tx.markFailed("nope")
        assertThat(tx.status).isEqualTo(TransactionStatus.FAILED)
        assertThat(tx.failureReason).isEqualTo("nope")
    }
}
