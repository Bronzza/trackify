package com.bananaleaf.childcare.trackify.model.dto.report

import com.bananaleaf.childcare.trackify.model.enums.BudgetPeriodType
import java.math.BigDecimal
import java.time.LocalDate

data class BudgetProgressDTO(
    val budgetId: Long,
    val budgetName: String,
    val budgetAmount: BigDecimal,
    val spentAmount: BigDecimal,
    val remainingAmount: BigDecimal,
    val progressPercentage: Double,
    val isOverBudget: Boolean,
    val startDate: LocalDate,
    val endDate: LocalDate?,
    val periodType: BudgetPeriodType?
)

data class BudgetReportResponseDTO(
    val organizationId: Long,
    val budgets: List<BudgetProgressDTO>
)
