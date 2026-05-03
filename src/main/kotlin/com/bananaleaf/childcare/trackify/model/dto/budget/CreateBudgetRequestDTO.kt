package com.bananaleaf.childcare.trackify.model.dto.budget

import com.bananaleaf.childcare.trackify.model.enums.BudgetPeriodType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import java.math.BigDecimal
import java.time.LocalDate

data class CreateBudgetRequestDTO(
    @field:NotBlank val name: String,
    @field:NotNull @field:Positive val budgetAmount: BigDecimal,
    @field:NotNull val periodType: BudgetPeriodType,
    @field:NotNull val startDate: LocalDate,
    val endDate: LocalDate? = null,
    val categoryIds: List<Long> = emptyList()
)
