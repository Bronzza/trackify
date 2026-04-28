package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.organization.CreateOrganizationRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.MemberResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.OrganizationResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.UpdateOrganizationRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.UpdateRoleRequestDTO
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.repository.UserRepository
import com.bananaleaf.childcare.trackify.service.OrganizationContextHolder
import com.bananaleaf.childcare.trackify.service.OrganizationService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/organizations")
class OrganizationController(
    private val organizationService: OrganizationService,
    private val organizationContextHolder: OrganizationContextHolder,
    private val userRepository: UserRepository
) {

    // POST /api/organizations — create a SHARED org
    @PostMapping
    fun createOrganization(
        @Valid @RequestBody request: CreateOrganizationRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<OrganizationResponseDTO> {
        val currentUser = userRepository.findByEmail(userDetails.username)
            .orElseThrow { RuntimeException("Authenticated user not found") }
        val org = organizationService.createSharedOrganization(request.name, currentUser)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(OrganizationResponseDTO(id = org.id!!, name = org.name, type = org.type, role = OrganizationRole.OWNER.name))
    }

    // GET /api/organizations — list all orgs for current user
    @GetMapping
    fun getOrganizations(
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<List<OrganizationResponseDTO>> {
        val currentUser = userRepository.findByEmail(userDetails.username)
            .orElseThrow { RuntimeException("Authenticated user not found") }
        val orgs = organizationService.getUserOrganizationsWithRole(currentUser).map {
            OrganizationResponseDTO(id = it.organization.id!!, name = it.organization.name, type = it.organization.type, role = it.role.name)
        }
        return ResponseEntity.ok(orgs)
    }

    // GET /api/organizations/{id} — get org detail (user must be member)
    @GetMapping("/{id}")
    fun getOrganization(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<OrganizationResponseDTO> {
        val currentUser = userRepository.findByEmail(userDetails.username)
            .orElseThrow { RuntimeException("Authenticated user not found") }
        val org = organizationService.getOrganizationById(id, currentUser)
        return ResponseEntity.ok(OrganizationResponseDTO(id = org.id!!, name = org.name, type = org.type))
    }

    // PUT /api/organizations/current — update org name (reads org from X-Organization-Id header)
    @PutMapping("/current")
    fun updateOrganization(
        @Valid @RequestBody request: UpdateOrganizationRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<OrganizationResponseDTO> {
        val currentUser = userRepository.findByEmail(userDetails.username)
            .orElseThrow { RuntimeException("Authenticated user not found") }
        val org = organizationContextHolder.resolve(httpRequest, currentUser)
        val updated = organizationService.updateOrganization(org.id!!, request.name, currentUser)
        return ResponseEntity.ok(OrganizationResponseDTO(id = updated.id!!, name = updated.name, type = updated.type))
    }

    // GET /api/organizations/members — list members (reads org from X-Organization-Id header)
    @GetMapping("/members")
    fun getMembers(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<List<MemberResponseDTO>> {
        val currentUser = userRepository.findByEmail(userDetails.username)
            .orElseThrow { RuntimeException("Authenticated user not found") }
        val org = organizationContextHolder.resolve(httpRequest, currentUser)
        val members = organizationService.getMembers(org.id!!, currentUser).map {
            MemberResponseDTO(
                userId = it.user.id!!,
                displayName = it.user.displayName,
                email = it.user.email,
                role = it.role.name,
                joinedAt = it.joinedAt
            )
        }
        return ResponseEntity.ok(members)
    }

    // DELETE /api/organizations/members/{userId} — remove member (reads org from X-Organization-Id header)
    @DeleteMapping("/members/{userId}")
    fun removeMember(
        @PathVariable userId: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val currentUser = userRepository.findByEmail(userDetails.username)
            .orElseThrow { RuntimeException("Authenticated user not found") }
        val org = organizationContextHolder.resolve(httpRequest, currentUser)
        organizationService.removeMember(org.id!!, userId, currentUser)
        return ResponseEntity.noContent().build()
    }

    // PUT /api/organizations/{id}/members/{userId}/role — update member role
    @PutMapping("/{id}/members/{userId}/role")
    fun updateMemberRole(
        @PathVariable id: Long,
        @PathVariable userId: Long,
        @Valid @RequestBody request: UpdateRoleRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<MemberResponseDTO> {
        val currentUser = userRepository.findByEmail(userDetails.username)
            .orElseThrow { RuntimeException("Authenticated user not found") }
        val mapping = organizationService.updateMemberRole(id, userId, request.role, currentUser)
        return ResponseEntity.ok(
            MemberResponseDTO(
                userId = mapping.user.id!!,
                displayName = mapping.user.displayName,
                email = mapping.user.email,
                role = mapping.role.name,
                joinedAt = mapping.joinedAt
            )
        )
    }
}
