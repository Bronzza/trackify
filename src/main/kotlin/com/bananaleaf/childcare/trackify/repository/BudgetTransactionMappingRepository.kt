package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.BudgetTransactionMapping
import com.bananaleaf.childcare.trackify.model.entity.BudgetTransactionMappingId
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.Optional

@Repository
interface BudgetTransactionMappingRepository : JpaRepository<BudgetTransactionMapping, BudgetTransactionMappingId> {

    @Query("SELECT m FROM BudgetTransactionMapping m WHERE m.budget.id = :budgetId")
    fun findByBudgetId(@Param("budgetId") budgetId: Long): List<BudgetTransactionMapping>

    @Query("SELECT m FROM BudgetTransactionMapping m WHERE m.budget.id = :budgetId AND m.transaction.id = :transactionId")
    fun findByBudgetIdAndTransactionId(
        @Param("budgetId") budgetId: Long,
        @Param("transactionId") transactionId: Long
    ): Optional<BudgetTransactionMapping>

    @Modifying
    @Transactional
    @Query("DELETE FROM BudgetTransactionMapping m WHERE m.budget.id = :budgetId AND m.transaction.id = :transactionId")
    fun deleteByBudgetIdAndTransactionId(
        @Param("budgetId") budgetId: Long,
        @Param("transactionId") transactionId: Long
    )
}
