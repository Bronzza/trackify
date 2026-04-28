package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import jakarta.servlet.http.HttpServletRequest
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.whenever
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class OrganizationContextHolderTest {

    @Mock lateinit var organizationRepository: OrganizationRepository
    @Mock lateinit var organizationUserMappingRepository: OrganizationUserMappingRepository
    @Mock lateinit var request: HttpServletRequest

    @InjectMocks lateinit var organizationContextHolder: OrganizationContextHolder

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

    @Test
    fun `resolve throws ValidationException when X-Organization-Id header is missing`() {
        whenever(request.getHeader("X-Organization-Id")).thenReturn(null)

        assertThrows<ValidationException> {
            organizationContextHolder.resolve(request, user)
        }
    }

    @Test
    fun `resolve throws ValidationException when header value is not numeric`() {
        whenever(request.getHeader("X-Organization-Id")).thenReturn("not-a-number")

        assertThrows<ValidationException> {
            organizationContextHolder.resolve(request, user)
        }
    }

    @Test
    fun `resolve throws NotFoundException when organization does not exist`() {
        whenever(request.getHeader("X-Organization-Id")).thenReturn("99")
        whenever(organizationRepository.findById(99L)).thenReturn(Optional.empty())

        assertThrows<NotFoundException> {
            organizationContextHolder.resolve(request, user)
        }
    }

    @Test
    fun `resolve throws AuthorizationException when user is not a member`() {
        whenever(request.getHeader("X-Organization-Id")).thenReturn("1")
        whenever(organizationRepository.findById(1L)).thenReturn(Optional.of(org))
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(1L, 1L)).thenReturn(false)

        assertThrows<AuthorizationException> {
            organizationContextHolder.resolve(request, user)
        }
    }

    @Test
    fun `resolve returns the organization on happy path`() {
        whenever(request.getHeader("X-Organization-Id")).thenReturn("1")
        whenever(organizationRepository.findById(1L)).thenReturn(Optional.of(org))
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(1L, 1L)).thenReturn(true)

        val result = organizationContextHolder.resolve(request, user)

        assertThat(result).isEqualTo(org)
    }
}
