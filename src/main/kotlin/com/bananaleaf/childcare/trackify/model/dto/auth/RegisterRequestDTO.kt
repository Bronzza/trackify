package com.bananaleaf.childcare.trackify.model.dto.auth

import com.bananaleaf.childcare.trackify.constants.ValidationMessages
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.Size

data class RegisterRequestDTO(
    @field:NotBlank(message = ValidationMessages.EMAIL_REQUIRED)
    @field:Email(message = ValidationMessages.VALID_EMAIL)
    val email: String,

    @field:NotBlank(message = ValidationMessages.PASSWORD_REQUIRED)
    @field:Size(min = 6, message = "Password must be at least 6 characters")
    val password: String,

    @field:NotBlank(message = "Display name is required")
    @field:Size(max = 50, message = "Display name must not exceed 50 characters")
    val displayName: String
)
