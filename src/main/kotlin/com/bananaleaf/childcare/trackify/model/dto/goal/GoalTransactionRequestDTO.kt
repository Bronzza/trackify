package com.bananaleaf.childcare.trackify.model.dto.goal

import jakarta.validation.constraints.NotNull

data class GoalTransactionRequestDTO(
    @field:NotNull val transactionId: Long
)
