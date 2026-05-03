package com.bananaleaf.childcare.trackify.model.dto.budget

import jakarta.validation.constraints.NotNull

data class BudgetTransactionRequestDTO(
    @field:NotNull val transactionId: Long
)
