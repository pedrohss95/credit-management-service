package com.creditmanagement.service

/** Outcome of a reconciliation run, useful for observability and for the manual trigger endpoint. */
data class ReconciliationResult(
    val scanned: Int,
    val completed: Int,
    val failed: Int,
    val stillPending: Int,
)

interface ReconciliationService {

    /**
     * Finds transactions that have been stuck in PENDING beyond the configured grace period and
     * drives each to a terminal state via the (idempotent) processor.
     */
    fun reconcilePending(): ReconciliationResult
}
