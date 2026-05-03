package com.bananaleaf.childcare.trackify.model.dto.budget

import com.bananaleaf.childcare.trackify.model.enums.BudgetPeriodType
import java.math.BigDecimal
import java.time.LocalDate

data class UpdateBudgetRequestDTO(
    val name: String? = null,
    val budgetAmount: BigDecimal? = null,
    val periodType: BudgetPeriodType? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null
)
