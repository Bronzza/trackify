package com.bananaleaf.childcare.trackify.model.dto.organization

import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.service.OrganizationWithRole

data class OrganizationResponseDTO(
    val id: Long,
    val name: String,
    val type: OrganizationType,
    val role: String? = null
)

fun Organization.toResponseDTO(role: OrganizationRole? = null) =
    OrganizationResponseDTO(id = id!!, name = name, type = type, role = role?.name)

fun OrganizationWithRole.toResponseDTO() =
    organization.toResponseDTO(role)
