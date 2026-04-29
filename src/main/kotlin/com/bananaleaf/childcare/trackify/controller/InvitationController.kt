package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthenticationException
import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.invitation.InvitationResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.invitation.InviteRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.invitation.toResponseDTO
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.repository.UserRepository
import com.bananaleaf.childcare.trackify.service.InvitationService
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RestController

@RestController
class InvitationController(
    private val invitationService: InvitationService,
    private val userRepository: UserRepository
) {

    @PostMapping("/api/organizations/{id}/invitations")
    fun inviteUser(
        @PathVariable id: Long,
        @Valid @RequestBody request: InviteRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<InvitationResponseDTO> {
        val invitation = invitationService.inviteUser(id, request.email, request.role, currentUser(userDetails))
        return ResponseEntity.status(HttpStatus.CREATED).body(invitation.toResponseDTO())
    }

    @GetMapping("/api/organizations/{id}/invitations")
    fun listInvitations(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<List<InvitationResponseDTO>> {
        val invitations = invitationService.listInvitations(id, currentUser(userDetails))
            .map { it.toResponseDTO() }
        return ResponseEntity.ok(invitations)
    }

    @PostMapping("/api/organizations/{id}/invitations/{invitationId}/resend")
    fun resendInvitation(
        @PathVariable id: Long,
        @PathVariable invitationId: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<InvitationResponseDTO> {
        val invitation = invitationService.resendInvitation(id, invitationId, currentUser(userDetails))
        return ResponseEntity.ok(invitation.toResponseDTO())
    }

    @DeleteMapping("/api/organizations/{id}/invitations/{invitationId}")
    fun cancelInvitation(
        @PathVariable id: Long,
        @PathVariable invitationId: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<Void> {
        invitationService.cancelInvitation(id, invitationId, currentUser(userDetails))
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/api/invitations/{token}/accept")
    fun acceptInvitation(
        @PathVariable token: String,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<Map<String, Any>> {
        val mapping = invitationService.acceptInvitation(token, currentUser(userDetails))
        return ResponseEntity.ok(mapOf(
            "organizationId" to mapping.organization.id!!,
            "role" to mapping.role.name
        ))
    }

    @PostMapping("/api/invitations/{token}/decline")
    fun declineInvitation(
        @PathVariable token: String,
        @AuthenticationPrincipal userDetails: CustomUserDetails
    ): ResponseEntity<Map<String, String>> {
        val invitation = invitationService.declineInvitation(token, currentUser(userDetails))
        return ResponseEntity.ok(mapOf("status" to invitation.status.name))
    }

    private fun currentUser(userDetails: CustomUserDetails): User =
        userRepository.findByEmail(userDetails.username)
            .orElseThrow { AuthenticationException(ErrorMessages.AUTHENTICATED_USER_NOT_FOUND) }
}
