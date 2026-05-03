package com.bananaleaf.childcare.trackify.model.dto.budget

import jakarta.validation.constraints.NotNull

data class BudgetCategoryRequestDTO(
    @field:NotNull val categoryId: Long
)
