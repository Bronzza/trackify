package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.exception.AuthenticationException
import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.organization.CreateOrganizationRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.MemberResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.OrganizationResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.UpdateOrganizationRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.UpdateRoleRequestDTO
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.User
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

    @PostMapping
    fun createOrganization(
        @Valid @RequestBody request: CreateOrganizationRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<OrganizationResponseDTO> {
        val org = organizationService.createSharedOrganization(request.name, currentUser(userDetails))
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(OrganizationResponseDTO(id = org.id!!, name = org.name, type = org.type, role = OrganizationRole.OWNER.name))
    }

    @GetMapping
    fun getOrganizations(
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<List<OrganizationResponseDTO>> {
        val orgs = organizationService.getUserOrganizationsWithRole(currentUser(userDetails)).map {
            OrganizationResponseDTO(id = it.organization.id!!, name = it.organization.name, type = it.organization.type, role = it.role.name)
        }
        return ResponseEntity.ok(orgs)
    }

    @GetMapping("/{id}")
    fun getOrganization(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<OrganizationResponseDTO> {
        val org = organizationService.getOrganizationById(id, currentUser(userDetails))
        return ResponseEntity.ok(OrganizationResponseDTO(id = org.id!!, name = org.name, type = org.type))
    }

    @PutMapping("/current")
    fun updateOrganization(
        @Valid @RequestBody request: UpdateOrganizationRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<OrganizationResponseDTO> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        val updated = organizationService.updateOrganization(org.id!!, request.name, user)
        return ResponseEntity.ok(OrganizationResponseDTO(id = updated.id!!, name = updated.name, type = updated.type))
    }

    @GetMapping("/members")
    fun getMembers(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<List<MemberResponseDTO>> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        val members = organizationService.getMembers(org.id!!, user).map { it.toMemberResponseDTO() }
        return ResponseEntity.ok(members)
    }

    @DeleteMapping("/members/{userId}")
    fun removeMember(
        @PathVariable userId: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        organizationService.removeMember(org.id!!, userId, user)
        return ResponseEntity.noContent().build()
    }

    @PutMapping("/{id}/members/{userId}/role")
    fun updateMemberRole(
        @PathVariable id: Long,
        @PathVariable userId: Long,
        @Valid @RequestBody request: UpdateRoleRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<MemberResponseDTO> {
        val mapping = organizationService.updateMemberRole(id, userId, request.role, currentUser(userDetails))
        return ResponseEntity.ok(mapping.toMemberResponseDTO())
    }

    private fun currentUser(userDetails: CustomUserDetails): User =
        userRepository.findByEmail(userDetails.username)
            .orElseThrow { AuthenticationException("Authenticated user not found") }

    private fun com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping.toMemberResponseDTO() =
        MemberResponseDTO(
            userId = user.id!!,
            displayName = user.displayName,
            email = user.email,
            role = role.name,
            joinedAt = joinedAt
        )
}
