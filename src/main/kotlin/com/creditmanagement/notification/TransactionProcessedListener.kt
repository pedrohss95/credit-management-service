package com.creditmanagement.notification

import org.springframework.scheduling.annotation.Async
import org.springframework.stereotype.Component
import org.springframework.transaction.event.TransactionPhase
import org.springframework.transaction.event.TransactionalEventListener

/**
 * Forwards processed-transaction events to the notification infrastructure.
 *
 * - [TransactionPhase.AFTER_COMMIT] guarantees we only notify about durably committed transactions —
 *   a rolled-back transaction never produces a misleading notification.
 * - [Async] keeps notification latency off the request path.
 */
@Component
class TransactionProcessedListener(private val publisher: NotificationPublisher) {

    @Async("notificationExecutor")
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    fun on(event: TransactionProcessedEvent) {
        publisher.publish(event)
    }
}
