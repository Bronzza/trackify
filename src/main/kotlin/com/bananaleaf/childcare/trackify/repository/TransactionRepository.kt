package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Transaction
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface TransactionRepository : JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    fun findByIdAndAccountOrganizationId(id: Long, orgId: Long): Optional<Transaction>

    fun existsByAccountId(accountId: Long): Boolean

    fun existsByCategoryId(categoryId: Long): Boolean

    fun findByOrganizationIdAndIdempotencyKey(orgId: Long, key: String): Optional<Transaction>

    fun findByTransferIdAndIdNot(transferId: String, excludeId: Long): Optional<Transaction>
}
