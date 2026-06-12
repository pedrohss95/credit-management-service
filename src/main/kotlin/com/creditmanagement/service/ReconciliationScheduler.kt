package com.creditmanagement.service

import org.springframework.scheduling.annotation.Scheduled
import org.springframework.stereotype.Component

/**
 * Periodically triggers reconciliation. The interval is configurable; reconciliation can also be
 * triggered on demand via the admin endpoint. Kept separate from the service so the business logic
 * stays free of scheduling concerns (Single Responsibility).
 */
@Component
class ReconciliationScheduler(private val reconciliationService: ReconciliationService) {

    @Scheduled(
        fixedDelayString = "\${credit.reconciliation.fixed-delay-ms:60000}",
        initialDelayString = "\${credit.reconciliation.initial-delay-ms:30000}",
    )
    fun runScheduled() {
        reconciliationService.reconcilePending()
    }
}
