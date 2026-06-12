package com.creditmanagement.integration

import com.creditmanagement.web.dto.BalanceResponse
import com.creditmanagement.web.dto.CreatePartnerRequest
import com.creditmanagement.web.dto.PartnerResponse
import com.creditmanagement.web.dto.TransactionRequest
import java.math.BigDecimal
import java.util.UUID
import java.util.concurrent.CountDownLatch
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicInteger
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus

/**
 * Proves the core requirement: under heavy concurrent debit load the balance is never overdrawn.
 * With a balance of 1000 and twenty concurrent 100-unit debits, exactly ten may succeed — the atomic
 * conditional UPDATE must serialise the rest.
 */
class ConcurrencyIT : AbstractIntegrationTest() {

    @Autowired
    lateinit var rest: TestRestTemplate

    private val debitCount = 20
    private val expectedSuccesses = 10

    @Test
    fun `concurrent debits never overdraw the balance`() {
        val partnerId = createPartner()
        credit(partnerId, "1000.00")

        val succeeded = AtomicInteger()
        val rejected = AtomicInteger()
        val pool = Executors.newFixedThreadPool(debitCount)
        val start = CountDownLatch(1)
        val done = CountDownLatch(debitCount)

        repeat(debitCount) {
            pool.submit {
                try {
                    start.await()
                    when (debit(partnerId, "100.00")) {
                        HttpStatus.CREATED -> succeeded.incrementAndGet()
                        HttpStatus.UNPROCESSABLE_ENTITY -> rejected.incrementAndGet()
                        else -> {}
                    }
                } finally {
                    done.countDown()
                }
            }
        }

        start.countDown()
        assertThat(done.await(30, TimeUnit.SECONDS)).isTrue()
        pool.shutdownNow()

        assertThat(succeeded.get()).isEqualTo(expectedSuccesses)
        assertThat(rejected.get()).isEqualTo(debitCount - expectedSuccesses)
        assertThat(balance(partnerId)).isEqualByComparingTo("0.00")
    }

    private fun createPartner(): UUID =
        rest.postForEntity(
            "/api/v1/partners",
            CreatePartnerRequest("HighLoad Partner"),
            PartnerResponse::class.java,
        ).body!!.id

    private fun credit(partnerId: UUID, amount: String) {
        rest.exchange(
            "/api/v1/partners/$partnerId/credits",
            HttpMethod.POST,
            entity(amount),
            String::class.java,
        )
    }

    private fun debit(partnerId: UUID, amount: String): HttpStatus =
        HttpStatus.valueOf(
            rest.exchange(
                "/api/v1/partners/$partnerId/debits",
                HttpMethod.POST,
                entity(amount),
                String::class.java,
            ).statusCode.value(),
        )

    private fun entity(amount: String) =
        HttpEntity(
            TransactionRequest(BigDecimal(amount), "reason"),
            HttpHeaders().apply { set("Idempotency-Key", UUID.randomUUID().toString()) },
        )

    private fun balance(partnerId: UUID): BigDecimal =
        rest.getForEntity("/api/v1/partners/$partnerId/balance", BalanceResponse::class.java).body!!.balance
}
