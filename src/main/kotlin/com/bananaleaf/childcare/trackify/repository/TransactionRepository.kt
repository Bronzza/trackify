package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Transaction
import com.bananaleaf.childcare.trackify.model.enums.TransactionType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.JpaSpecificationExecutor
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.math.BigDecimal
import java.util.Optional

@Repository
interface TransactionRepository : JpaRepository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    fun findByIdAndAccountOrganizationId(id: Long, orgId: Long): Optional<Transaction>

    fun existsByAccountId(accountId: Long): Boolean

    fun existsByCategoryId(categoryId: Long): Boolean

    fun findByOrganizationIdAndIdempotencyKey(orgId: Long, key: String): Optional<Transaction>

    fun findByTransferIdAndIdNot(transferId: String, excludeId: Long): Optional<Transaction>

    @Query("SELECT SUM(t.amount) FROM Transaction t WHERE t.goal.id = :goalId AND t.type IN :types")
    fun sumAmountByGoalIdAndTypes(
        @Param("goalId") goalId: Long,
        @Param("types") types: Collection<TransactionType>
    ): BigDecimal?
}
