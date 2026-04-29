package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Invitation
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.InvitationStatus
import com.bananaleaf.childcare.trackify.repository.InvitationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.UserRepository
import org.springframework.stereotype.Service
import java.time.LocalDateTime
import java.util.UUID

@Service
class InvitationService(
    private val invitationRepository: InvitationRepository,
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository,
    private val userRepository: UserRepository,
    private val organizationSecurityService: OrganizationSecurityService
) {

    companion object {
        private const val INVITATION_NOT_FOUND = "Invitation not found"
    }

    fun inviteUser(orgId: Long, email: String, role: OrganizationRole, currentUser: User): Invitation {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)

        if (invitationRepository.existsByOrganizationIdAndEmailAndStatus(orgId, email, InvitationStatus.PENDING)) {
            throw ConflictException("A pending invitation already exists for '$email' in this organization")
        }

        userRepository.findByEmail(email).ifPresent { existingUser ->
            if (existingUser.id != null &&
                organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, existingUser.id!!)) {
                throw ConflictException("User '$email' is already a member of this organization")
            }
        }

        val org = organizationRepository.findById(orgId)
            .orElseThrow { NotFoundException(ErrorMessages.ORGANIZATION_NOT_FOUND) }

        val invitation = Invitation(
            organization = org,
            email = email,
            token = UUID.randomUUID().toString(),
            role = role,
            expiresAt = LocalDateTime.now().plusDays(7),
            createdBy = currentUser
        )
        return invitationRepository.save(invitation)
    }

    fun listInvitations(orgId: Long, currentUser: User): List<Invitation> {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        return invitationRepository.findByOrganizationId(orgId)
    }

    fun resendInvitation(orgId: Long, invitationId: Long, currentUser: User): Invitation {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        val invitation = invitationRepository.findById(invitationId)
            .orElseThrow { NotFoundException(INVITATION_NOT_FOUND) }
        if (invitation.status != InvitationStatus.PENDING) {
            throw ValidationException("Can only resend PENDING invitations")
        }
        invitation.expiresAt = LocalDateTime.now().plusDays(7)
        return invitationRepository.save(invitation)
    }

    fun cancelInvitation(orgId: Long, invitationId: Long, currentUser: User) {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        val invitation = invitationRepository.findById(invitationId)
            .orElseThrow { NotFoundException(INVITATION_NOT_FOUND) }
        if (invitation.status != InvitationStatus.PENDING) {
            throw ValidationException("Can only cancel PENDING invitations")
        }
        invitationRepository.delete(invitation)
    }

    fun acceptInvitation(token: String, currentUser: User): OrganizationUserMapping {
        val invitation = invitationRepository.findByToken(token)
            .orElseThrow { NotFoundException(INVITATION_NOT_FOUND) }
        validatePendingAndNotExpired(invitation)
        if (!invitation.email.equals(currentUser.email, ignoreCase = true)) {
            throw AuthorizationException("This invitation is for a different email address")
        }
        if (organizationUserMappingRepository.existsByOrganizationIdAndUserId(
                invitation.organization.id!!, currentUser.id!!)) {
            throw ConflictException("You are already a member of this organization")
        }
        val mapping = OrganizationUserMapping(
            organization = invitation.organization,
            user = currentUser,
            role = invitation.role
        )
        organizationUserMappingRepository.save(mapping)
        invitation.status = InvitationStatus.ACCEPTED
        invitationRepository.save(invitation)
        return mapping
    }

    fun declineInvitation(token: String, currentUser: User): Invitation {
        val invitation = invitationRepository.findByToken(token)
            .orElseThrow { NotFoundException(INVITATION_NOT_FOUND) }
        validatePendingAndNotExpired(invitation)
        invitation.status = InvitationStatus.DECLINED
        return invitationRepository.save(invitation)
    }

    fun discoverPendingInvitations(email: String): List<Invitation> =
        invitationRepository.findByEmailAndStatus(email, InvitationStatus.PENDING)
            .filter { it.expiresAt.isAfter(LocalDateTime.now()) }

    private fun validatePendingAndNotExpired(invitation: Invitation) {
        if (invitation.status != InvitationStatus.PENDING) {
            throw ValidationException("Invitation is no longer pending")
        }
        if (invitation.expiresAt.isBefore(LocalDateTime.now())) {
            throw ValidationException("Invitation has expired")
        }
    }
}
