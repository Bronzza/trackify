package com.bananaleaf.childcare.trackify.model.dto.tag

import jakarta.validation.constraints.NotBlank

data class CreateTagRequestDTO(
    @field:NotBlank val name: String
)
