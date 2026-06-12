package com.creditmanagement.notification

/**
 * Abstraction over the external notification/messaging system. Business code depends only on this
 * interface (Dependency Inversion), so the simulated implementation can be replaced by a real broker
 * (Kafka, RabbitMQ, SNS) without any other change.
 */
interface NotificationPublisher {
    fun publish(event: TransactionProcessedEvent)
}
