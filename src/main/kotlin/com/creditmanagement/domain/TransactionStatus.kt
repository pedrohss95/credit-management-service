package com.creditmanagement.domain

/**
 * Lifecycle of a transaction.
 *
 * A transaction is born [PENDING], then settles into a terminal state once processed: [COMPLETED]
 * when the balance movement was applied, or [FAILED] when it could not be (e.g. insufficient funds).
 * A transaction may remain [PENDING] if processing was interrupted — the reconciliation process is
 * responsible for driving such transactions to a terminal state.
 */
enum class TransactionStatus {
    PENDING,
    COMPLETED,
    FAILED;

    fun isTerminal(): Boolean = this == COMPLETED || this == FAILED
}
