package com.bananaleaf.childcare.trackify.model.dto.goal

import java.math.BigDecimal
import java.time.LocalDate

data class UpdateGoalRequestDTO(
    val name: String? = null,
    val targetAmount: BigDecimal? = null,
    val targetDate: LocalDate? = null
)
