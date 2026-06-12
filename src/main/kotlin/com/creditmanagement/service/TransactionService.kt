package com.creditmanagement.service

import com.creditmanagement.domain.Transaction
import com.creditmanagement.domain.TransactionStatus
import com.creditmanagement.domain.exception.InsufficientBalanceException
import com.creditmanagement.domain.exception.PartnerNotFoundException
import com.creditmanagement.domain.exception.TransactionNotFoundException
import java.util.UUID
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable

interface TransactionService {

    /**
     * Adds credit to a partner. Idempotent on the command's key.
     *
     * @throws PartnerNotFoundException if the partner does not exist
     */
    fun credit(command: TransactionCommand): Transaction

    /**
     * Consumes credit from a partner, validating the balance. Idempotent on the command's key.
     *
     * @throws PartnerNotFoundException    if the partner does not exist
     * @throws InsufficientBalanceException if the balance is insufficient
     */
    fun debit(command: TransactionCommand): Transaction

    /** @throws TransactionNotFoundException if the transaction does not exist */
    fun getTransaction(transactionId: UUID): Transaction

    /** Transaction history for a partner, optionally filtered by status, most recent first. */
    fun getHistory(partnerId: UUID, status: TransactionStatus?, pageable: Pageable): Page<Transaction>
}
