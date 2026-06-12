package com.creditmanagement.service

import com.creditmanagement.domain.Transaction
import java.util.UUID

/**
 * Drives a pending transaction to a terminal state. Used both by the synchronous request path and by
 * the reconciliation job; both rely on the underlying operation being idempotent and retry-safe.
 */
interface TransactionProcessor {

    /**
     * Processes the transaction, retrying transient infrastructure failures. If processing cannot
     * complete even after retries, the transaction is left PENDING for the reconciliation job to pick
     * up later, and the (still pending) transaction is returned.
     */
    fun process(transactionId: UUID): Transaction
}
