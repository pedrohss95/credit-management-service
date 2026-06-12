package com.creditmanagement.config

import java.util.concurrent.Executor
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor

/**
 * Dedicated thread pool for asynchronous notification dispatch, isolating it from request-serving
 * threads so notification latency never slows transaction processing.
 */
@Configuration
class AsyncConfig {

    @Bean(name = ["notificationExecutor"])
    fun notificationExecutor(): Executor =
        ThreadPoolTaskExecutor().apply {
            corePoolSize = 4
            maxPoolSize = 16
            queueCapacity = 1_000
            setThreadNamePrefix("notify-")
            initialize()
        }
}
