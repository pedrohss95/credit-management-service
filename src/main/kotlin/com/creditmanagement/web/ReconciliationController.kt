package com.creditmanagement.web

import com.creditmanagement.service.ReconciliationResult
import com.creditmanagement.service.ReconciliationService
import io.swagger.v3.oas.annotations.Operation
import io.swagger.v3.oas.annotations.tags.Tag
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

/**
 * Operational endpoint to trigger reconciliation on demand, in addition to the scheduled run. Useful
 * for tests and for operators resolving a backlog after an incident.
 */
@RestController
@RequestMapping("/api/v1/admin/reconciliation")
@Tag(name = "Reconciliation", description = "Pending-transaction reconciliation (operations)")
class ReconciliationController(private val reconciliationService: ReconciliationService) {

    @PostMapping("/run")
    @Operation(summary = "Run pending-transaction reconciliation now")
    fun run(): ReconciliationResult = reconciliationService.reconcilePending()
}
