package com.bananaleaf.childcare.trackify.model.dto.organization

import com.bananaleaf.childcare.trackify.model.enums.OrganizationType

data class OrganizationResponseDTO(
    val id: Long,
    val name: String,
    val type: OrganizationType,
    val role: String? = null
)
