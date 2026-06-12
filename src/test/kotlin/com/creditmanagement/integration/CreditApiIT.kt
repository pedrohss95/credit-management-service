package com.creditmanagement.integration

import com.creditmanagement.domain.TransactionStatus
import com.creditmanagement.web.dto.BalanceResponse
import com.creditmanagement.web.dto.CreatePartnerRequest
import com.creditmanagement.web.dto.PartnerResponse
import com.creditmanagement.web.dto.TransactionRequest
import com.creditmanagement.web.dto.TransactionResponse
import java.math.BigDecimal
import java.util.UUID
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import org.springframework.boot.test.web.client.TestRestTemplate
import org.springframework.http.HttpEntity
import org.springframework.http.HttpHeaders
import org.springframework.http.HttpMethod
import org.springframework.http.HttpStatus

class CreditApiIT : AbstractIntegrationTest() {

    @Autowired
    lateinit var rest: TestRestTemplate

    private fun createPartner(name: String): UUID =
        rest.postForEntity("/api/v1/partners", CreatePartnerRequest(name), PartnerResponse::class.java)
            .body!!
            .id

    private fun transact(
        partnerId: UUID,
        kind: String,
        amount: String,
        key: String = UUID.randomUUID().toString(),
    ) = rest.exchange(
        "/api/v1/partners/$partnerId/$kind",
        HttpMethod.POST,
        HttpEntity(
            TransactionRequest(BigDecimal(amount), "reason"),
            HttpHeaders().apply { set("Idempotency-Key", key) },
        ),
        TransactionResponse::class.java,
    )

    private fun balance(partnerId: UUID): BigDecimal =
        rest.getForEntity("/api/v1/partners/$partnerId/balance", BalanceResponse::class.java).body!!.balance

    @Test
    fun `credit then debit updates the balance and records history`() {
        val partnerId = createPartner("Acme")
        assertThat(balance(partnerId)).isEqualByComparingTo("0.00")

        val credit = transact(partnerId, "credits", "1000.00")
        assertThat(credit.statusCode).isEqualTo(HttpStatus.CREATED)
        assertThat(credit.body!!.status).isEqualTo(TransactionStatus.COMPLETED)
        assertThat(balance(partnerId)).isEqualByComparingTo("1000.00")

        val debit = transact(partnerId, "debits", "300.00")
        assertThat(debit.body!!.status).isEqualTo(TransactionStatus.COMPLETED)
        assertThat(balance(partnerId)).isEqualByComparingTo("700.00")

        val history = rest.getForEntity(
            "/api/v1/partners/$partnerId/transactions",
            String::class.java,
        )
        assertThat(history.statusCode).isEqualTo(HttpStatus.OK)
        assertThat(history.body).contains("CREDIT", "DEBIT")
    }

    @Test
    fun `debit beyond balance is rejected with 422`() {
        val partnerId = createPartner("Globex")
        transact(partnerId, "credits", "100.00")

        val response = rest.exchange(
            "/api/v1/partners/$partnerId/debits",
            HttpMethod.POST,
            HttpEntity(
                TransactionRequest(BigDecimal("500.00"), "too much"),
                HttpHeaders().apply { set("Idempotency-Key", UUID.randomUUID().toString()) },
            ),
            String::class.java,
        )

        assertThat(response.statusCode).isEqualTo(HttpStatus.UNPROCESSABLE_ENTITY)
        // Balance untouched.
        assertThat(balance(partnerId)).isEqualByComparingTo("100.00")
    }

    @Test
    fun `same idempotency key never creates a duplicate transaction`() {
        val partnerId = createPartner("Initech")
        val key = UUID.randomUUID().toString()

        val first = transact(partnerId, "credits", "250.00", key)
        val second = transact(partnerId, "credits", "250.00", key)

        // Same transaction id returned, and the balance moved only once.
        assertThat(first.body!!.id).isEqualTo(second.body!!.id)
        assertThat(balance(partnerId)).isEqualByComparingTo("250.00")
    }

    @Test
    fun `missing idempotency key is a 400`() {
        val partnerId = createPartner("Hooli")
        val response = rest.postForEntity(
            "/api/v1/partners/$partnerId/credits",
            TransactionRequest(BigDecimal("10.00"), "no key"),
            String::class.java,
        )
        assertThat(response.statusCode).isEqualTo(HttpStatus.BAD_REQUEST)
    }
}
