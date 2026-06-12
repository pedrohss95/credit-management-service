package com.creditmanagement.web.dto

import com.creditmanagement.domain.Partner
import io.swagger.v3.oas.annotations.media.Schema
import jakarta.validation.constraints.NotBlank
import java.math.BigDecimal
import java.time.Instant
import java.util.UUID

data class CreatePartnerRequest(
    @field:Schema(example = "Acme Distribution Ltd")
    @field:NotBlank
    val name: String,
)

data class PartnerResponse(
    val id: UUID,
    val name: String,
    val balance: BigDecimal,
    val createdAt: Instant,
    val updatedAt: Instant,
) {
    companion object {
        fun from(partner: Partner) =
            PartnerResponse(partner.id, partner.name, partner.balance, partner.createdAt, partner.updatedAt)
    }
}

data class BalanceResponse(val partnerId: UUID, val balance: BigDecimal)
