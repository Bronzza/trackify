package com.bananaleaf.childcare.trackify.model.dto.organization

import com.bananaleaf.childcare.trackify.constants.ValidationMessages
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class UpdateOrganizationRequestDTO(
    @field:NotBlank(message = ValidationMessages.ORGANIZATION_NAME_REQUIRED)
    @field:Size(max = 255, message = ValidationMessages.ORGANIZATION_NAME_MAX_LENGTH)
    val name: String
)
