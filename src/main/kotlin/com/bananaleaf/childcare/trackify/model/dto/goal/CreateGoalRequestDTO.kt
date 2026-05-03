package com.bananaleaf.childcare.trackify.model.dto.goal

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import java.math.BigDecimal
import java.time.LocalDate

data class CreateGoalRequestDTO(
    @field:NotBlank val name: String,
    @field:NotNull @field:Positive val targetAmount: BigDecimal,
    val targetDate: LocalDate? = null
)
