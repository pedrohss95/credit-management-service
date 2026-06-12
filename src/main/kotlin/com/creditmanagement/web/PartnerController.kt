package com.creditmanagement.web

import com.creditmanagement.service.PartnerService
import com.creditmanagement.web.dto.BalanceResponse
import com.creditmanagement.web.dto.CreatePartnerRequest
import com.creditmanagement.web.dto.PartnerResponse
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import jakarta.validation.Valid
import java.net.URI
import java.util.UUID
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/v1/partners")
@Tag(name = "Partners", description = "Partner registration and balance queries")
class PartnerController(private val partnerService: PartnerService) {

    @PostMapping
    @Operation(summary = "Register a partner")
    fun create(@Valid @RequestBody request: CreatePartnerRequest): ResponseEntity<PartnerResponse> {
        val partner = partnerService.createPartner(request.name)
        return ResponseEntity.created(URI.create("/api/v1/partners/${partner.id}"))
            .body(PartnerResponse.from(partner))
    }

    @GetMapping("/{partnerId}")
    @Operation(summary = "Get a partner")
    fun getPartner(@PathVariable partnerId: UUID): PartnerResponse =
        PartnerResponse.from(partnerService.getPartner(partnerId))

    @GetMapping("/{partnerId}/balance")
    @Operation(summary = "Get a partner's current credit balance")
    fun getBalance(@PathVariable partnerId: UUID): BalanceResponse =
        BalanceResponse(partnerId, partnerService.getBalance(partnerId))
}
