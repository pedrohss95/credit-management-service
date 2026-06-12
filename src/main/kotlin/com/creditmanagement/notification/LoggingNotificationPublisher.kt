package com.creditmanagement.notification

import org.slf4j.LoggerFactory
import org.springframework.retry.annotation.Backoff
import org.springframework.retry.annotation.Recover
import org.springframework.retry.annotation.Retryable
import org.springframework.stereotype.Component

/**
 * Simulated messaging integration.
 *
 * In production this would serialise the event and publish it to a topic/queue. Here it logs a
 * structured message so the integration point is observable and testable. The call is wrapped with
 * [Retryable] to model a flaky external dependency: a failing publish is retried with exponential
 * backoff, and [recover] is the dead-letter fallback once attempts are exhausted — so a notification
 * problem never loses data nor blocks transaction processing.
 */
@Component
class LoggingNotificationPublisher : NotificationPublisher {

    private val log = LoggerFactory.getLogger(javaClass)

    @Retryable(
        retryFor = [NotificationDeliveryException::class],
        maxAttempts = 4,
        backoff = Backoff(delay = 200, multiplier = 2.0),
    )
    override fun publish(event: TransactionProcessedEvent) {
        // A real broker client would go here; failures should throw NotificationDeliveryException to
        // engage the retry policy.
        log.info(
            "[messaging] transaction.processed -> transactionId={}, partnerId={}, type={}, amount={}, at={}",
            event.transactionId,
            event.partnerId,
            event.type,
            event.amount,
            event.occurredAt,
        )
    }

    @Recover
    fun recover(ex: NotificationDeliveryException, event: TransactionProcessedEvent) {
        log.error(
            "[messaging] giving up after retries, routing to dead-letter -> transactionId={}",
            event.transactionId,
            ex,
        )
    }
}

/** Thrown by a notification publisher when delivery to the external system fails transiently. */
class NotificationDeliveryException(message: String, cause: Throwable? = null) :
    RuntimeException(message, cause)
