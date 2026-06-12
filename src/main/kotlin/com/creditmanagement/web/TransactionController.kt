package com.creditmanagement.web

import com.creditmanagement.domain.TransactionStatus
import com.creditmanagement.service.TransactionCommand
import com.creditmanagement.service.TransactionService
import com.creditmanagement.web.dto.PageResponse
import com.creditmanagement.web.dto.TransactionRequest
import com.creditmanagement.web.dto.TransactionResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.Parameter
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import jakarta.validation.constraints.NotBlank
import java.net.URI
import java.util.UUID
import org.springframework.data.domain.Pageable
import org.springframework.data.web.PageableDefault
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestHeader
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import org.springframework.validation.annotation.Validated

@RestController
@RequestMapping("/api/v1")
@Validated
@Tag(name = "Transactions", description = "Credit/debit operations and transaction history")
class TransactionController(private val transactionService: TransactionService) {

    @PostMapping("/partners/{partnerId}/credits")
    @Operation(
        summary = "Add credits to a partner",
        description = "Idempotent: repeating a request with the same Idempotency-Key returns the same transaction.",
    )
    fun credit(
        @PathVariable partnerId: UUID,
        @Parameter(description = "Unique key that makes the operation safe to retry", required = true)
        @RequestHeader("Idempotency-Key") @NotBlank idempotencyKey: String,
        @Valid @RequestBody request: TransactionRequest,
    ): ResponseEntity<TransactionResponse> =
        created(transactionService.credit(command(partnerId, request, idempotencyKey)))

    @PostMapping("/partners/{partnerId}/debits")
    @Operation(
        summary = "Consume credits from a partner",
        description = "Validates the balance. Idempotent on the Idempotency-Key header.",
    )
    fun debit(
        @PathVariable partnerId: UUID,
        @Parameter(description = "Unique key that makes the operation safe to retry", required = true)
        @RequestHeader("Idempotency-Key") @NotBlank idempotencyKey: String,
        @Valid @RequestBody request: TransactionRequest,
    ): ResponseEntity<TransactionResponse> =
        created(transactionService.debit(command(partnerId, request, idempotencyKey)))

    @GetMapping("/partners/{partnerId}/transactions")
    @Operation(summary = "List a partner's transaction history")
    fun history(
        @PathVariable partnerId: UUID,
        @RequestParam(required = false) status: TransactionStatus?,
        @PageableDefault(size = 20) pageable: Pageable,
    ): PageResponse<TransactionResponse> =
        PageResponse.from(transactionService.getHistory(partnerId, status, pageable)) {
            TransactionResponse.from(it)
        }

    @GetMapping("/transactions/{transactionId}")
    @Operation(summary = "Get a transaction by id (e.g. to poll a pending one)")
    fun getTransaction(@PathVariable transactionId: UUID): TransactionResponse =
        TransactionResponse.from(transactionService.getTransaction(transactionId))

    private fun command(partnerId: UUID, request: TransactionRequest, idempotencyKey: String) =
        TransactionCommand(partnerId, request.amount, request.reason, idempotencyKey)

    private fun created(transaction: com.creditmanagement.domain.Transaction): ResponseEntity<TransactionResponse> =
        ResponseEntity.created(URI.create("/api/v1/transactions/${transaction.id}"))
            .body(TransactionResponse.from(transaction))
}
