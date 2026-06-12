package com.creditmanagement.config

import io.swagger.v3.oas.models.OpenAPI
import io.swagger.v3.oas.models.info.Contact
import io.swagger.v3.oas.models.info.Info
import org.springframework.context.annotation.Bean
import org.springframework.context.annotation.Configuration

@Configuration
class OpenApiConfig {

    @Bean
    fun creditManagementOpenApi(): OpenAPI =
        OpenAPI().info(
            Info()
                .title("Partner Credit Management API")
                .description(
                    "Microservice for managing partner credits in a B2B platform: balance queries, " +
                        "credit/debit transactions with idempotency, transaction history, pending-" +
                        "transaction reconciliation and external notifications.",
                )
                .version("1.0.0")
                .contact(Contact().name("Credit Management Team")),
        )
}
