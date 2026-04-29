package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthenticationException
import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.organization.CreateOrganizationRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.MemberResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.OrganizationResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.UpdateOrganizationRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.UpdateRoleRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.toMemberResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.organization.toResponseDTO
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
    ): ResponseEntity<OrganizationResponseDTO> =
        ResponseEntity.status(HttpStatus.CREATED)
            .body(organizationService.createSharedOrganization(request.name, currentUser(userDetails)).toResponseDTO())

    @GetMapping
    fun getOrganizations(
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<List<OrganizationResponseDTO>> =
        ResponseEntity.ok(organizationService.getUserOrganizationsWithRole(currentUser(userDetails)).map { it.toResponseDTO() })

    @GetMapping("/{id}")
    fun getOrganization(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<OrganizationResponseDTO> =
        ResponseEntity.ok(organizationService.getOrganizationById(id, currentUser(userDetails)).toResponseDTO())

    @PutMapping("/current")
    fun updateOrganization(
        @Valid @RequestBody request: UpdateOrganizationRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<OrganizationResponseDTO> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(organizationService.updateOrganization(org.id!!, request.name, user).toResponseDTO())
    }

    @GetMapping("/members")
    fun getMembers(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<List<MemberResponseDTO>> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(organizationService.getMembers(org.id!!, user).map { it.toMemberResponseDTO() })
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
    ): ResponseEntity<MemberResponseDTO> =
        ResponseEntity.ok(organizationService.updateMemberRole(id, userId, request.role, currentUser(userDetails)).toMemberResponseDTO())

    private fun currentUser(userDetails: CustomUserDetails): User =
        userRepository.findByEmail(userDetails.username)
            .orElseThrow { AuthenticationException(ErrorMessages.AUTHENTICATED_USER_NOT_FOUND) }
}
