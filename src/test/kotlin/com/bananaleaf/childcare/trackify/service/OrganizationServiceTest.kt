package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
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
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class OrganizationServiceTest {

    @Mock lateinit var organizationRepository: OrganizationRepository
    @Mock lateinit var organizationUserMappingRepository: OrganizationUserMappingRepository
    @Mock lateinit var userRepository: UserRepository
    @Mock lateinit var organizationSecurityService: OrganizationSecurityService
    @Mock lateinit var categoryService: CategoryService

    @InjectMocks lateinit var organizationService: OrganizationService

    private val owner = User(
        id = 1L,
        email = "owner@example.com",
        passwordHash = "hash",
        displayName = "Owner",
        role = "ROLE_USER",
        authProvider = AuthProvider.EMAIL
    )

    private fun savedOrg(name: String, type: OrganizationType) =
        Organization(id = 1L, name = name, type = type, createdBy = owner, updatedBy = owner)

    // ── createOrganizationWithOwner ───────────────────────────────────────────

    @Test
    fun `createOrganizationWithOwner saves org with correct type`() {
        whenever(organizationRepository.save(any<Organization>())).thenReturn(savedOrg("Owner's Personal", OrganizationType.PERSONAL))
        whenever(organizationUserMappingRepository.save(any<OrganizationUserMapping>())).thenAnswer { it.arguments[0] as OrganizationUserMapping }

        organizationService.createOrganizationWithOwner("Owner's Personal", owner, OrganizationType.PERSONAL)

        val captor = argumentCaptor<Organization>()
        verify(organizationRepository).save(captor.capture())
        assertThat(captor.firstValue.type).isEqualTo(OrganizationType.PERSONAL)
        assertThat(captor.firstValue.name).isEqualTo("Owner's Personal")
    }

    @Test
    fun `createOrganizationWithOwner creates OWNER mapping`() {
        val org = savedOrg("Test", OrganizationType.PERSONAL)
        whenever(organizationRepository.save(any<Organization>())).thenReturn(org)
        whenever(organizationUserMappingRepository.save(any<OrganizationUserMapping>())).thenAnswer { it.arguments[0] as OrganizationUserMapping }

        organizationService.createOrganizationWithOwner("Test", owner, OrganizationType.PERSONAL)

        val captor = argumentCaptor<OrganizationUserMapping>()
        verify(organizationUserMappingRepository).save(captor.capture())
        assertThat(captor.firstValue.role).isEqualTo(OrganizationRole.OWNER)
        assertThat(captor.firstValue.user).isEqualTo(owner)
    }

    @Test
    fun `createOrganizationWithOwner returns saved org`() {
        val expected = savedOrg("Test", OrganizationType.SHARED)
        whenever(organizationRepository.save(any<Organization>())).thenReturn(expected)
        whenever(organizationUserMappingRepository.save(any<OrganizationUserMapping>())).thenAnswer { it.arguments[0] as OrganizationUserMapping }

        val result = organizationService.createOrganizationWithOwner("Test", owner, OrganizationType.SHARED)

        assertThat(result).isEqualTo(expected)
    }

    // ── addUserToOrganization ─────────────────────────────────────────────────

    @Test
    fun `addUserToOrganization happy path saves mapping and returns it`() {
        val user = User(id = 2L, email = "user@example.com", passwordHash = "hash", displayName = "User", role = "ROLE_USER", authProvider = AuthProvider.EMAIL)
        val org = savedOrg("Test Org", OrganizationType.SHARED)
        whenever(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user))
        whenever(organizationRepository.findOrganizationByName("Test Org")).thenReturn(Optional.of(org))
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(1L, 2L)).thenReturn(false)
        whenever(organizationUserMappingRepository.save(any<OrganizationUserMapping>())).thenAnswer { it.arguments[0] }

        val result = organizationService.addUserToOrganization("Test Org", "user@example.com")

        assertThat(result.role).isEqualTo(OrganizationRole.MEMBER)
        assertThat(result.user).isEqualTo(user)
        assertThat(result.organization).isEqualTo(org)
    }

    @Test
    fun `addUserToOrganization throws NotFoundException when user not found`() {
        whenever(userRepository.findByEmail("unknown@example.com")).thenReturn(Optional.empty())

        assertThrows<NotFoundException> {
            organizationService.addUserToOrganization("Test Org", "unknown@example.com")
        }
    }

    @Test
    fun `addUserToOrganization throws NotFoundException when org not found`() {
        val user = User(id = 2L, email = "user@example.com", passwordHash = "hash", displayName = "User", role = "ROLE_USER", authProvider = AuthProvider.EMAIL)
        whenever(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user))
        whenever(organizationRepository.findOrganizationByName("Unknown Org")).thenReturn(Optional.empty())

        assertThrows<NotFoundException> {
            organizationService.addUserToOrganization("Unknown Org", "user@example.com")
        }
    }

    @Test
    fun `addUserToOrganization throws ConflictException when already a member`() {
        val user = User(id = 2L, email = "user@example.com", passwordHash = "hash", displayName = "User", role = "ROLE_USER", authProvider = AuthProvider.EMAIL)
        val org = savedOrg("Test Org", OrganizationType.SHARED)
        whenever(userRepository.findByEmail("user@example.com")).thenReturn(Optional.of(user))
        whenever(organizationRepository.findOrganizationByName("Test Org")).thenReturn(Optional.of(org))
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(1L, 2L)).thenReturn(true)

        assertThrows<ConflictException> {
            organizationService.addUserToOrganization("Test Org", "user@example.com")
        }
    }

    // ── getUserOrganizations ──────────────────────────────────────────────────

    @Test
    fun `getUserOrganizations returns mapped organizations`() {
        val org1 = Organization(id = 1L, name = "Org 1", type = OrganizationType.PERSONAL, createdBy = owner, updatedBy = owner)
        val org2 = Organization(id = 2L, name = "Org 2", type = OrganizationType.SHARED, createdBy = owner, updatedBy = owner)
        whenever(organizationUserMappingRepository.findByUser(owner)).thenReturn(listOf(
            OrganizationUserMapping(organization = org1, user = owner, role = OrganizationRole.OWNER),
            OrganizationUserMapping(organization = org2, user = owner, role = OrganizationRole.MEMBER)
        ))

        val result = organizationService.getUserOrganizations(owner)

        assertThat(result).containsExactly(org1, org2)
    }

    @Test
    fun `getUserOrganizations returns empty list when user has no memberships`() {
        whenever(organizationUserMappingRepository.findByUser(owner)).thenReturn(emptyList())

        assertThat(organizationService.getUserOrganizations(owner)).isEmpty()
    }
}
