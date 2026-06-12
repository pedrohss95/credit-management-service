package com.creditmanagement.repository

import com.creditmanagement.domain.Partner
import java.math.BigDecimal
import java.util.UUID
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param

interface PartnerRepository : JpaRepository<Partner, UUID> {

    /**
     * Atomically adds credit to a partner's balance in a single statement, so concurrent credits can
     * never lose an update.
     *
     * @return rows affected: 1 on success, 0 if the partner does not exist
     */
    @Modifying
    @Query(
        """
        UPDATE Partner p
           SET p.balance = p.balance + :amount,
               p.updatedAt = CURRENT_TIMESTAMP
         WHERE p.id = :partnerId
        """,
    )
    fun addBalance(@Param("partnerId") partnerId: UUID, @Param("amount") amount: BigDecimal): Int

    /**
     * Atomically debits a partner's balance, but only if the balance is sufficient. The check and the
     * debit are a single statement, so the database serialises concurrent debits and the balance can
     * never go negative — this is the core race-condition guard.
     *
     * @return rows affected: 1 on success, 0 if the partner is missing or has insufficient balance
     */
    @Modifying
    @Query(
        """
        UPDATE Partner p
           SET p.balance = p.balance - :amount,
               p.updatedAt = CURRENT_TIMESTAMP
         WHERE p.id = :partnerId
           AND p.balance >= :amount
        """,
    )
    fun debitBalance(@Param("partnerId") partnerId: UUID, @Param("amount") amount: BigDecimal): Int
}
