package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.model.dto.auth.AuthResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.auth.LoginRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.auth.RegisterRequestDTO
import com.bananaleaf.childcare.trackify.service.AuthService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/auth")
class AuthController(private val authService: AuthService) {

    @PostMapping("/register")
    fun register(@Valid @RequestBody request: RegisterRequestDTO): ResponseEntity<AuthResponseDTO> =
        ResponseEntity.status(HttpStatus.CREATED).body(authService.register(request))

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequestDTO): ResponseEntity<AuthResponseDTO> =
        ResponseEntity.ok(authService.login(request))
}
