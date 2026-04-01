package com.bananaleaf.childcare.trackify.model.dto.auth

data class RegisterRequestDTO(
    val email: String,
    val password: String,
    val displayName: String,
    val organizationName: String? = null,
)