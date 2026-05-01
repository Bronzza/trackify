package com.bananaleaf.childcare.trackify.model.dto.account

import jakarta.validation.constraints.NotBlank
import java.math.BigDecimal

data class CreateAccountRequestDTO(
    @field:NotBlank val name: String,
    val initialBalance: BigDecimal = BigDecimal.ZERO,
    val currency: String = "USD"
)
