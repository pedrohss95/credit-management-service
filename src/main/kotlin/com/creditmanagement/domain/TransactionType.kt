package com.creditmanagement.domain

/** Direction of a credit movement. */
enum class TransactionType {
    /** Adds credit to a partner's balance. */
    CREDIT,

    /** Consumes credit from a partner's balance. */
    DEBIT,
}
