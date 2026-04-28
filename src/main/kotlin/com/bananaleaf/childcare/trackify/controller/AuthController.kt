package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.exception.AuthenticationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.auth.AuthResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.auth.LoginRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.auth.RegisterRequestDTO
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.repository.UserRepository
import com.bananaleaf.childcare.trackify.service.OrganizationService
import com.bananaleaf.childcare.trackify.service.utils.JwtUtil
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.BadCredentialsException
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
    fun register(@Valid @RequestBody request: RegisterRequestDTO): ResponseEntity<AuthResponseDTO> {
        if (userRepository.findByEmail(request.email).isPresent) {
            throw ConflictException("Email '${request.email}' is already registered")
        }

        val user = User(
            email = request.email,
            passwordHash = passwordEncoder.encode(request.password),
            role = "ROLE_USER",
            authProvider = AuthProvider.EMAIL,
            displayName = request.displayName
        )
        userRepository.save(user)

        val personalOrg = organizationService.createOrganizationWithOwner(
            "${request.displayName}'s Personal",
            user,
            OrganizationType.PERSONAL
        )

        val token = jwtUtil.generateToken(user.email)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(AuthResponseDTO(token, user.displayName, personalOrg.id))
    }

    @PostMapping("/login")
    fun login(@Valid @RequestBody request: LoginRequestDTO): ResponseEntity<AuthResponseDTO> {
        val authentication = try {
            authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken(request.email, request.password)
            )
        } catch (ex: BadCredentialsException) {
            throw AuthenticationException("Invalid email or password")
        }

        val principal = authentication.principal as CustomUserDetails
        val token = jwtUtil.generateToken(principal.username)

        return ResponseEntity.ok(AuthResponseDTO(token, principal.getDisplayName()))
    }
}
