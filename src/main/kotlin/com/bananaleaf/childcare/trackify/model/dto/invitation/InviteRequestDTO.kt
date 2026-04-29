package com.bananaleaf.childcare.trackify.model.dto.invitation

import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull

data class InviteRequestDTO(
    @field:NotBlank @field:Email val email: String,
    @field:NotNull val role: OrganizationRole
)
