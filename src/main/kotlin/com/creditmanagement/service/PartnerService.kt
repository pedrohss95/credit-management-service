package com.creditmanagement.service

import com.creditmanagement.domain.Partner
import com.creditmanagement.domain.exception.PartnerNotFoundException
import java.math.BigDecimal
import java.util.UUID

interface PartnerService {

    fun createPartner(name: String): Partner

    /** @throws PartnerNotFoundException if the partner does not exist */
    fun getPartner(partnerId: UUID): Partner

    /** Current balance for a partner; cached for hot reads. */
    fun getBalance(partnerId: UUID): BigDecimal
}
