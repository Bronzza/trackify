package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertDoesNotThrow
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.whenever
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class OrganizationSecurityServiceTest {

    @Mock lateinit var organizationUserMappingRepository: OrganizationUserMappingRepository

    @InjectMocks lateinit var organizationSecurityService: OrganizationSecurityService

    private val user = User(
        id = 1L,
        email = "user@example.com",
        passwordHash = "hash",
        displayName = "User",
        role = "ROLE_USER",
        authProvider = AuthProvider.EMAIL
    )
    private val org = Organization(
        id = 1L,
        name = "Test Org",
        type = OrganizationType.SHARED,
        createdBy = user,
        updatedBy = user
    )

    private fun stubRole(role: OrganizationRole) {
        val mapping = OrganizationUserMapping(organization = org, user = user, role = role)
        whenever(organizationUserMappingRepository.findByOrganizationIdAndUserId(1L, 1L))
            .thenReturn(Optional.of(mapping))
    }

    private fun stubNotMember() {
        whenever(organizationUserMappingRepository.findByOrganizationIdAndUserId(1L, 1L))
            .thenReturn(Optional.empty())
    }

    // ── requireRole ───────────────────────────────────────────────────────────

    @Test
    fun `requireRole passes when OWNER satisfies MEMBER requirement`() {
        stubRole(OrganizationRole.OWNER)
        assertDoesNotThrow { organizationSecurityService.requireRole(1L, 1L, OrganizationRole.MEMBER) }
    }

    @Test
    fun `requireRole passes when OWNER satisfies ADMIN requirement`() {
        stubRole(OrganizationRole.OWNER)
        assertDoesNotThrow { organizationSecurityService.requireRole(1L, 1L, OrganizationRole.ADMIN) }
    }

    @Test
    fun `requireRole passes when role exactly matches requirement`() {
        stubRole(OrganizationRole.ADMIN)
        assertDoesNotThrow { organizationSecurityService.requireRole(1L, 1L, OrganizationRole.ADMIN) }
    }

    @Test
    fun `requireRole throws AuthorizationException when MEMBER requires ADMIN`() {
        stubRole(OrganizationRole.MEMBER)
        assertThrows<AuthorizationException> {
            organizationSecurityService.requireRole(1L, 1L, OrganizationRole.ADMIN)
        }
    }

    @Test
    fun `requireRole throws AuthorizationException when ADMIN requires OWNER`() {
        stubRole(OrganizationRole.ADMIN)
        assertThrows<AuthorizationException> {
            organizationSecurityService.requireRole(1L, 1L, OrganizationRole.OWNER)
        }
    }

    @Test
    fun `requireRole throws NotFoundException when user is not a member`() {
        stubNotMember()
        assertThrows<NotFoundException> {
            organizationSecurityService.requireRole(1L, 1L, OrganizationRole.MEMBER)
        }
    }

    // ── getUserRole ───────────────────────────────────────────────────────────

    @Test
    fun `getUserRole returns the correct role`() {
        stubRole(OrganizationRole.ADMIN)
        assertThat(organizationSecurityService.getUserRole(1L, 1L)).isEqualTo(OrganizationRole.ADMIN)
    }

    @Test
    fun `getUserRole throws NotFoundException when not a member`() {
        stubNotMember()
        assertThrows<NotFoundException> {
            organizationSecurityService.getUserRole(1L, 1L)
        }
    }
}
