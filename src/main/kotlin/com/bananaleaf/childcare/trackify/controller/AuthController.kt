package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.model.dto.auth.AuthResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.auth.LoginRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.auth.RegisterRequestDTO
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.repository.UserRepository
import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.service.OrganizationService
import com.bananaleaf.childcare.trackify.service.utils.JwtUtil
import org.springframework.http.ResponseEntity
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/auth")
class AuthController(
    private val authenticationManager: AuthenticationManager,
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val organizationService: OrganizationService,
    private val jwtUtil: JwtUtil
) {

    @PostMapping("/register")
    fun register(@RequestBody request: RegisterRequestDTO): ResponseEntity<AuthResponseDTO> {
        if (userRepository.findByEmail(request.email).isPresent) {
            return ResponseEntity.badRequest().build()
        }

        val user = saveUser(request)
        val organizationName = addUserToOrganization(request, user)

        val token = jwtUtil.generateToken(user.email)
        return ResponseEntity.ok(AuthResponseDTO(token, user.displayName, organizationName))
    }

    @PostMapping("/login")
    fun login(@RequestBody request: LoginRequestDTO): ResponseEntity<AuthResponseDTO> {
        val authentication = authenticationManager.authenticate(
            UsernamePasswordAuthenticationToken(request.email, request.password)
        )

        val principal = authentication.principal as CustomUserDetails
        val token = jwtUtil.generateToken(principal.username)

        val user = userRepository.findByEmail(request.email).orElse(null)
        val firstOrganizationNameOrEmptyString = user.let {
            organizationService.getUserOrganizations(it).firstOrNull()?.name ?: ""
        }

        return ResponseEntity.ok(AuthResponseDTO(token, principal.getDisplayName(), firstOrganizationNameOrEmptyString))
    }

    private fun addUserToOrganization(request: RegisterRequestDTO, user: User): String {
        return request.organizationName?.let {
            organizationService.createOrganizationWithOwner(request.organizationName, user)
        }?.name ?: ""
    }


    private fun saveUser(request: RegisterRequestDTO): User {
        val user = User(
            email = request.email,
            passwordHash = passwordEncoder.encode(request.password),
            role = "ROLE_USER",
            authProvider = AuthProvider.EMAIL,
            displayName = request.displayName
        )

        userRepository.save(user)
        return user
    }
}
