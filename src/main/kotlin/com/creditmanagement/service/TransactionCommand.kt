package com.creditmanagement.service

import java.math.BigDecimal
import java.util.UUID

/**
 * Input for a credit or debit operation. [idempotencyKey] makes the operation safe to retry: the
 * same key always maps to the same single transaction.
 */
data class TransactionCommand(
    val partnerId: UUID,
    val amount: BigDecimal,
    val reason: String,
    val idempotencyKey: String,
)
