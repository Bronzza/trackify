package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.BudgetCategoryMapping
import com.bananaleaf.childcare.trackify.model.entity.BudgetCategoryMappingId
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Modifying
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import org.springframework.transaction.annotation.Transactional
import java.util.Optional

@Repository
interface BudgetCategoryMappingRepository : JpaRepository<BudgetCategoryMapping, BudgetCategoryMappingId> {

    @Query("SELECT m FROM BudgetCategoryMapping m WHERE m.budget.id = :budgetId")
    fun findByBudgetId(@Param("budgetId") budgetId: Long): List<BudgetCategoryMapping>

    @Query("SELECT m FROM BudgetCategoryMapping m WHERE m.budget.id IN :budgetIds")
    fun findByBudgetIdIn(@Param("budgetIds") budgetIds: List<Long>): List<BudgetCategoryMapping>

    @Query("SELECT m FROM BudgetCategoryMapping m WHERE m.budget.id = :budgetId AND m.category.id = :categoryId")
    fun findByBudgetIdAndCategoryId(
        @Param("budgetId") budgetId: Long,
        @Param("categoryId") categoryId: Long
    ): Optional<BudgetCategoryMapping>

    @Modifying
    @Transactional
    @Query("DELETE FROM BudgetCategoryMapping m WHERE m.budget.id = :budgetId AND m.category.id = :categoryId")
    fun deleteByBudgetIdAndCategoryId(
        @Param("budgetId") budgetId: Long,
        @Param("categoryId") categoryId: Long
    )
}
