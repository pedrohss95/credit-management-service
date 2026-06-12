package com.creditmanagement.notification

import com.creditmanagement.domain.TransactionType
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/**
 * Emitted when a significant transaction has been processed and committed. Carries plain data (no JPA
 * entity) so it can be safely handed to an asynchronous, post-commit listener.
 */
data class TransactionProcessedEvent(
    val transactionId: UUID,
    val partnerId: UUID,
    val type: TransactionType,
    val amount: BigDecimal,
    val occurredAt: Instant,
)
