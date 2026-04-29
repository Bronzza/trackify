package com.bananaleaf.childcare.trackify.service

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
import com.bananaleaf.childcare.trackify.service.utils.JwtUtil
import org.springframework.context.annotation.Lazy
import org.springframework.security.authentication.AuthenticationManager
import org.springframework.security.authentication.BadCredentialsException
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken
import org.springframework.security.crypto.password.PasswordEncoder
import org.springframework.stereotype.Service

@Service
class AuthService(
    private val userRepository: UserRepository,
    private val passwordEncoder: PasswordEncoder,
    private val organizationService: OrganizationService,
    private val authenticationManager: AuthenticationManager,
    private val jwtUtil: JwtUtil,
    @Lazy private val invitationService: InvitationService
) {

    companion object {
        private const val DEFAULT_ROLE = "ROLE_USER"
    }

    fun register(request: RegisterRequestDTO): AuthResponseDTO {
        if (userRepository.findByEmail(request.email).isPresent) {
            throw ConflictException("Email '${request.email}' is already registered")
        }
        val user = User(
            email = request.email,
            passwordHash = passwordEncoder.encode(request.password),
            role = DEFAULT_ROLE,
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
        val pendingCount = invitationService.discoverPendingInvitations(request.email).size
        return AuthResponseDTO(token, user.displayName, personalOrg.id, pendingCount.takeIf { it > 0 })
    }

    fun login(request: LoginRequestDTO): AuthResponseDTO {
        val authentication = try {
            authenticationManager.authenticate(
                UsernamePasswordAuthenticationToken(request.email, request.password)
            )
        } catch (ex: BadCredentialsException) {
            throw AuthenticationException("Invalid email or password")
        }
        val principal = authentication.principal as CustomUserDetails
        val token = jwtUtil.generateToken(principal.username)
        return AuthResponseDTO(token, principal.getDisplayName())
    }
}
