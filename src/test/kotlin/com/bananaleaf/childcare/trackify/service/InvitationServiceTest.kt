package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Invitation
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.InvitationStatus
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.repository.InvitationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.UserRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping
import org.mockito.kotlin.any
import org.mockito.kotlin.doNothing
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.LocalDateTime
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class InvitationServiceTest {

    @Mock lateinit var invitationRepository: InvitationRepository
    @Mock lateinit var organizationRepository: OrganizationRepository
    @Mock lateinit var organizationUserMappingRepository: OrganizationUserMappingRepository
    @Mock lateinit var userRepository: UserRepository
    @Mock lateinit var organizationSecurityService: OrganizationSecurityService

    @InjectMocks lateinit var invitationService: InvitationService

    private val owner = User(id = 1L, email = "owner@example.com", passwordHash = "hash",
        displayName = "Owner", role = "ROLE_USER", authProvider = AuthProvider.EMAIL)
    private val invitee = User(id = 2L, email = "invitee@example.com", passwordHash = "hash",
        displayName = "Invitee", role = "ROLE_USER", authProvider = AuthProvider.EMAIL)
    private val org = Organization(id = 10L, name = "Test Org", type = OrganizationType.SHARED,
        createdBy = owner, updatedBy = owner)

    private fun pendingInvitation(email: String = "invitee@example.com", expired: Boolean = false) = Invitation(
        id = 5L,
        organization = org,
        email = email,
        token = "test-token-uuid",
        role = OrganizationRole.MEMBER,
        status = InvitationStatus.PENDING,
        expiresAt = if (expired) LocalDateTime.now().minusHours(1) else LocalDateTime.now().plusDays(7),
        createdBy = owner
    )

    private fun acceptedInvitation() = Invitation(
        id = 5L, organization = org, email = "invitee@example.com", token = "test-token",
        role = OrganizationRole.MEMBER, status = InvitationStatus.ACCEPTED,
        expiresAt = LocalDateTime.now().plusDays(7), createdBy = owner
    )

    // ── inviteUser ────────────────────────────────────────────────────────────

    @Test
    fun `inviteUser_shouldSaveAndReturnInvitation_whenValid`() {
        doNothing().whenever(organizationSecurityService).requireRole(any(), any(), any())
        whenever(invitationRepository.existsByOrganizationIdAndEmailAndStatus(10L, "invitee@example.com", InvitationStatus.PENDING)).thenReturn(false)
        whenever(userRepository.findByEmail("invitee@example.com")).thenReturn(Optional.empty())
        whenever(organizationRepository.findById(10L)).thenReturn(Optional.of(org))
        whenever(invitationRepository.save(any<Invitation>())).thenAnswer { it.arguments[0] as Invitation }

        val result = invitationService.inviteUser(10L, "invitee@example.com", OrganizationRole.MEMBER, owner)

        assertThat(result.email).isEqualTo("invitee@example.com")
        assertThat(result.status).isEqualTo(InvitationStatus.PENDING)
        verify(invitationRepository).save(any<Invitation>())
    }

    @Test
    fun `inviteUser_shouldThrowConflictException_whenPendingInvitationAlreadyExists`() {
        doNothing().whenever(organizationSecurityService).requireRole(any(), any(), any())
        whenever(invitationRepository.existsByOrganizationIdAndEmailAndStatus(10L, "invitee@example.com", InvitationStatus.PENDING)).thenReturn(true)

        assertThrows<ConflictException> {
            invitationService.inviteUser(10L, "invitee@example.com", OrganizationRole.MEMBER, owner)
        }
    }

    @Test
    fun `inviteUser_shouldThrowConflictException_whenInviteeIsAlreadyMember`() {
        doNothing().whenever(organizationSecurityService).requireRole(any(), any(), any())
        whenever(invitationRepository.existsByOrganizationIdAndEmailAndStatus(10L, "invitee@example.com", InvitationStatus.PENDING)).thenReturn(false)
        whenever(userRepository.findByEmail("invitee@example.com")).thenReturn(Optional.of(invitee))
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(10L, 2L)).thenReturn(true)

        assertThrows<ConflictException> {
            invitationService.inviteUser(10L, "invitee@example.com", OrganizationRole.MEMBER, owner)
        }
    }

    @Test
    fun `inviteUser_shouldThrowAuthorizationException_whenCallerLacksRole`() {
        doThrow(AuthorizationException("insufficient role")).whenever(organizationSecurityService)
            .requireRole(any(), any(), any())

        assertThrows<AuthorizationException> {
            invitationService.inviteUser(10L, "invitee@example.com", OrganizationRole.MEMBER, owner)
        }
    }

    // ── resendInvitation ──────────────────────────────────────────────────────

    @Test
    fun `resendInvitation_shouldResetExpiryAndSave_whenInvitationIsPending`() {
        doNothing().whenever(organizationSecurityService).requireRole(any(), any(), any())
        val invitation = pendingInvitation()
        val originalExpiry = invitation.expiresAt
        whenever(invitationRepository.findById(5L)).thenReturn(Optional.of(invitation))
        whenever(invitationRepository.save(any<Invitation>())).thenAnswer { it.arguments[0] as Invitation }

        val result = invitationService.resendInvitation(10L, 5L, owner)

        assertThat(result.expiresAt).isAfter(originalExpiry)
    }

    @Test
    fun `resendInvitation_shouldThrowValidationException_whenInvitationIsNotPending`() {
        doNothing().whenever(organizationSecurityService).requireRole(any(), any(), any())
        whenever(invitationRepository.findById(5L)).thenReturn(Optional.of(acceptedInvitation()))

        assertThrows<ValidationException> { invitationService.resendInvitation(10L, 5L, owner) }
    }

    @Test
    fun `resendInvitation_shouldThrowNotFoundException_whenInvitationDoesNotExist`() {
        doNothing().whenever(organizationSecurityService).requireRole(any(), any(), any())
        whenever(invitationRepository.findById(99L)).thenReturn(Optional.empty())

        assertThrows<NotFoundException> { invitationService.resendInvitation(10L, 99L, owner) }
    }

    // ── cancelInvitation ──────────────────────────────────────────────────────

    @Test
    fun `cancelInvitation_shouldDeleteInvitation_whenPending`() {
        doNothing().whenever(organizationSecurityService).requireRole(any(), any(), any())
        val invitation = pendingInvitation()
        whenever(invitationRepository.findById(5L)).thenReturn(Optional.of(invitation))

        invitationService.cancelInvitation(10L, 5L, owner)

        verify(invitationRepository).delete(invitation)
    }

    @Test
    fun `cancelInvitation_shouldThrowValidationException_whenNotPending`() {
        doNothing().whenever(organizationSecurityService).requireRole(any(), any(), any())
        whenever(invitationRepository.findById(5L)).thenReturn(Optional.of(acceptedInvitation()))

        assertThrows<ValidationException> { invitationService.cancelInvitation(10L, 5L, owner) }
    }

    // ── acceptInvitation ──────────────────────────────────────────────────────

    @Test
    fun `acceptInvitation_shouldCreateMappingAndMarkAccepted_whenValid`() {
        val invitation = pendingInvitation(email = invitee.email)
        whenever(invitationRepository.findByToken("test-token-uuid")).thenReturn(Optional.of(invitation))
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(10L, 2L)).thenReturn(false)
        whenever(organizationUserMappingRepository.save(any<OrganizationUserMapping>())).thenAnswer { it.arguments[0] as OrganizationUserMapping }
        whenever(invitationRepository.save(any<Invitation>())).thenAnswer { it.arguments[0] as Invitation }

        val mapping = invitationService.acceptInvitation("test-token-uuid", invitee)

        assertThat(mapping.role).isEqualTo(OrganizationRole.MEMBER)
        assertThat(invitation.status).isEqualTo(InvitationStatus.ACCEPTED)
    }

    @Test
    fun `acceptInvitation_shouldThrowNotFoundException_whenTokenUnknown`() {
        whenever(invitationRepository.findByToken("bad-token")).thenReturn(Optional.empty())

        assertThrows<NotFoundException> { invitationService.acceptInvitation("bad-token", invitee) }
    }

    @Test
    fun `acceptInvitation_shouldThrowValidationException_whenTokenIsExpired`() {
        val expired = pendingInvitation(email = invitee.email, expired = true)
        whenever(invitationRepository.findByToken("test-token-uuid")).thenReturn(Optional.of(expired))

        assertThrows<ValidationException> { invitationService.acceptInvitation("test-token-uuid", invitee) }
    }

    @Test
    fun `acceptInvitation_shouldThrowValidationException_whenInvitationAlreadyAccepted`() {
        val accepted = acceptedInvitation()
        whenever(invitationRepository.findByToken("test-token")).thenReturn(Optional.of(accepted))

        assertThrows<ValidationException> { invitationService.acceptInvitation("test-token", invitee) }
    }

    @Test
    fun `acceptInvitation_shouldThrowAuthorizationException_whenEmailDoesNotMatch`() {
        val invitation = pendingInvitation(email = "other@example.com")
        whenever(invitationRepository.findByToken("test-token-uuid")).thenReturn(Optional.of(invitation))

        assertThrows<AuthorizationException> { invitationService.acceptInvitation("test-token-uuid", invitee) }
    }

    @Test
    fun `acceptInvitation_shouldThrowConflictException_whenAlreadyMember`() {
        val invitation = pendingInvitation(email = invitee.email)
        whenever(invitationRepository.findByToken("test-token-uuid")).thenReturn(Optional.of(invitation))
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(10L, 2L)).thenReturn(true)

        assertThrows<ConflictException> { invitationService.acceptInvitation("test-token-uuid", invitee) }
    }

    // ── declineInvitation ─────────────────────────────────────────────────────

    @Test
    fun `declineInvitation_shouldMarkDeclined_whenPendingAndNotExpired`() {
        val invitation = pendingInvitation(email = invitee.email)
        whenever(invitationRepository.findByToken("test-token-uuid")).thenReturn(Optional.of(invitation))
        whenever(invitationRepository.save(any<Invitation>())).thenAnswer { it.arguments[0] as Invitation }

        val result = invitationService.declineInvitation("test-token-uuid", invitee)

        assertThat(result.status).isEqualTo(InvitationStatus.DECLINED)
    }

    @Test
    fun `declineInvitation_shouldThrowValidationException_whenExpired`() {
        val expired = pendingInvitation(email = invitee.email, expired = true)
        whenever(invitationRepository.findByToken("test-token-uuid")).thenReturn(Optional.of(expired))

        assertThrows<ValidationException> { invitationService.declineInvitation("test-token-uuid", invitee) }
    }

    @Test
    fun `declineInvitation_shouldThrowValidationException_whenAlreadyAccepted`() {
        whenever(invitationRepository.findByToken("test-token")).thenReturn(Optional.of(acceptedInvitation()))

        assertThrows<ValidationException> { invitationService.declineInvitation("test-token", invitee) }
    }

    // ── discoverPendingInvitations ────────────────────────────────────────────

    @Test
    fun `discoverPendingInvitations_shouldReturnNonExpiredPendingInvitations`() {
        val valid = pendingInvitation()
        val expired = pendingInvitation(expired = true)
        whenever(invitationRepository.findByEmailAndStatus("invitee@example.com", InvitationStatus.PENDING))
            .thenReturn(listOf(valid, expired))

        val result = invitationService.discoverPendingInvitations("invitee@example.com")

        assertThat(result).hasSize(1)
        assertThat(result[0]).isSameAs(valid)
    }

    @Test
    fun `discoverPendingInvitations_shouldReturnEmptyList_whenNoneExist`() {
        whenever(invitationRepository.findByEmailAndStatus("nobody@example.com", InvitationStatus.PENDING))
            .thenReturn(emptyList())

        assertThat(invitationService.discoverPendingInvitations("nobody@example.com")).isEmpty()
    }
}
