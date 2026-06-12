package com.creditmanagement.config

import com.github.benmanes.caffeine.cache.Caffeine
import java.time.Duration
import org.springframework.cache.CacheManager
import org.springframework.cache.caffeine.CaffeineCacheManager
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

/** Cache names used across the application. */
object CacheNames {
    const val PARTNER_BALANCE = "partnerBalance"
}

/**
 * In-memory caching with Caffeine. Partner balance reads are hot and cheap to cache; entries are
 * evicted explicitly whenever a balance changes (see the transaction processor), and a short TTL
 * bounds staleness as a safety net.
 */
@Configuration
class CacheConfig {

    @Bean
    fun cacheManager(): CacheManager {
        val manager = CaffeineCacheManager(CacheNames.PARTNER_BALANCE)
        manager.setCaffeine(
            Caffeine.newBuilder()
                .maximumSize(50_000)
                .expireAfterWrite(Duration.ofSeconds(60)),
        )
        return manager
    }
}
