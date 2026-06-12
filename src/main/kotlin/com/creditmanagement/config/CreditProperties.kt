package com.creditmanagement.config

import java.math.BigDecimal
import org.springframework.boot.context.properties.ConfigurationProperties

/**
 * Tunable business/operational settings, bound from the `credit.*` namespace in application.yml.
 */
@ConfigurationProperties(prefix = "credit")
data class CreditProperties(
    val notification: Notification = Notification(),
    val reconciliation: Reconciliation = Reconciliation(),
) {
    data class Notification(
        /** Transactions with amount >= this threshold trigger an external notification. */
        val significantAmountThreshold: BigDecimal = BigDecimal("10000"),
    )

    data class Reconciliation(
        /** A transaction is only reconciled once it has been pending for at least this long (seconds). */
        val pendingForSeconds: Long = 30,
        /** Max number of pending transactions resolved per reconciliation run. */
        val batchSize: Int = 200,
    )
}
