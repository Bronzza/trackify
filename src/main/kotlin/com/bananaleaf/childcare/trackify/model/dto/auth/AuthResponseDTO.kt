package com.bananaleaf.childcare.trackify.model.dto.auth

data class AuthResponseDTO(
    val token: String,
    val displayName: String,
    val personalOrganizationId: Long? = null,
    val pendingInvitations: Int? = null
)
