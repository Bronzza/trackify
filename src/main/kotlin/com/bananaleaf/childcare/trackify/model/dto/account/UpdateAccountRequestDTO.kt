package com.bananaleaf.childcare.trackify.model.dto.account

import jakarta.validation.constraints.NotBlank

data class UpdateAccountRequestDTO(
    @field:NotBlank val name: String
)
