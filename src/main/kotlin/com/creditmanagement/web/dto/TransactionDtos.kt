package com.creditmanagement.web.dto

import com.creditmanagement.domain.Transaction
import com.creditmanagement.domain.TransactionStatus
import com.creditmanagement.domain.TransactionType
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Positive
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

/** Body for a credit or debit request. The idempotency key travels in the `Idempotency-Key` header. */
data class TransactionRequest(
    @field:Schema(example = "1500.00", description = "Amount to move; must be greater than zero")
    @field:Positive
    val amount: BigDecimal,

    @field:Schema(example = "Sales report #4821")
    @field:NotBlank
    val reason: String,
)

data class TransactionResponse(
    val id: UUID,
    val partnerId: UUID,
    val type: TransactionType,
    val amount: BigDecimal,
    val reason: String,
    val status: TransactionStatus,
    val failureReason: String?,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(transaction: Transaction) =
            TransactionResponse(
                id = transaction.id,
                partnerId = transaction.partnerId,
                type = transaction.type,
                amount = transaction.amount,
                reason = transaction.reason,
                status = transaction.status,
                failureReason = transaction.failureReason,
                createdAt = transaction.createdAt,
                updatedAt = transaction.updatedAt,
            )
    }
}
