package com.bananaleaf.childcare.trackify.model.dto.organization

import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import jakarta.validation.constraints.NotNull

data class UpdateRoleRequestDTO(
    @field:NotNull(message = "Role is required")
    val role: OrganizationRole
)
