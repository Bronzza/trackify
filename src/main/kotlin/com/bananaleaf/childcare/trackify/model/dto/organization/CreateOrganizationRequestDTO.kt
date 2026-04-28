package com.bananaleaf.childcare.trackify.model.dto.organization

import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class CreateOrganizationRequestDTO(
    @field:NotBlank(message = "Organization name is required")
    @field:Size(max = 255, message = "Organization name must not exceed 255 characters")
    val name: String
)
