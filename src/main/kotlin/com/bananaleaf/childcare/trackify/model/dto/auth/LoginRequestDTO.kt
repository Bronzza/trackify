package com.bananaleaf.childcare.trackify.model.dto.auth

import com.bananaleaf.childcare.trackify.constants.ValidationMessages
import jakarta.validation.constraints.Email
import jakarta.validation.constraints.NotBlank

data class LoginRequestDTO(
    @field:NotBlank(message = ValidationMessages.EMAIL_REQUIRED)
    @field:Email(message = ValidationMessages.VALID_EMAIL)
    val email: String,

    @field:NotBlank(message = ValidationMessages.PASSWORD_REQUIRED)
    val password: String
)
