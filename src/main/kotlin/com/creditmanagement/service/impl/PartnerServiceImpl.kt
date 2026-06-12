package com.creditmanagement.service.impl

import com.creditmanagement.config.CacheNames
import com.creditmanagement.domain.Partner
import com.creditmanagement.domain.exception.PartnerNotFoundException
import com.creditmanagement.repository.PartnerRepository
import com.creditmanagement.service.PartnerService
import java.math.BigDecimal
import java.util.UUID
import org.springframework.cache.annotation.Cacheable
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional

@Service
class PartnerServiceImpl(private val partnerRepository: PartnerRepository) : PartnerService {

    @Transactional
    override fun createPartner(name: String): Partner =
        partnerRepository.save(Partner.create(name))

    @Transactional(readOnly = true)
    override fun getPartner(partnerId: UUID): Partner =
        partnerRepository.findById(partnerId).orElseThrow { PartnerNotFoundException(partnerId) }

    @Cacheable(CacheNames.PARTNER_BALANCE, key = "#partnerId")
    @Transactional(readOnly = true)
    override fun getBalance(partnerId: UUID): BigDecimal =
        getPartner(partnerId).balance
}
