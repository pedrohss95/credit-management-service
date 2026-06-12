package com.creditmanagement.domain.exception

import java.math.BigDecimal
import java.util.UUID

/** Root of all business-rule violations, so the web layer can translate them uniformly to HTTP. */
sealed class DomainException(message: String) : RuntimeException(message)

class PartnerNotFoundException(partnerId: UUID) :
    DomainException("Partner $partnerId was not found")

class TransactionNotFoundException(transactionId: UUID) :
    DomainException("Transaction $transactionId was not found")

class InsufficientBalanceException(partnerId: UUID, requested: BigDecimal, available: BigDecimal) :
    DomainException(
        "Partner $partnerId has insufficient balance: requested $requested, available $available",
    )
