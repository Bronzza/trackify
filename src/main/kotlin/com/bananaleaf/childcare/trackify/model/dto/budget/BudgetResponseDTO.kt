package com.bananaleaf.childcare.trackify.model.dto.budget

import com.bananaleaf.childcare.trackify.model.entity.Budget
import com.bananaleaf.childcare.trackify.model.enums.BudgetPeriodType
import java.math.BigDecimal
import java.time.LocalDate

data class BudgetResponseDTO(
    val id: Long,
    val name: String,
    val budgetAmount: BigDecimal,
    val periodType: BudgetPeriodType?,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val currentSpending: BigDecimal,
    val categoryIds: List<Long>
)

fun Budget.toResponseDTO(currentSpending: BigDecimal, categoryIds: List<Long>) = BudgetResponseDTO(
    id = id!!,
    name = name,
    budgetAmount = budgetAmount,
    periodType = periodType,
    startDate = startDate,
    endDate = endDate,
    currentSpending = currentSpending,
    categoryIds = categoryIds
)
