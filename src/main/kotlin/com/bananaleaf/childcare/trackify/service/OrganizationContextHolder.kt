package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import jakarta.servlet.http.HttpServletRequest
import org.springframework.stereotype.Component

@Component
class OrganizationContextHolder(
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository
) {

    fun resolve(request: HttpServletRequest, currentUser: User): Organization {
        val headerValue = request.getHeader("X-Organization-Id")
            ?: throw ValidationException("X-Organization-Id header is required")

        val orgId = headerValue.toLongOrNull()
            ?: throw ValidationException("Invalid organization ID: must be a numeric value")

        val organization = organizationRepository.findById(orgId)
            .orElseThrow { NotFoundException(ErrorMessages.ORGANIZATION_NOT_FOUND) }

        val isMember = organizationUserMappingRepository
            .existsByOrganizationIdAndUserId(orgId, currentUser.id!!)
        if (!isMember) {
            throw AuthorizationException(ErrorMessages.ACCESS_DENIED_TO_ORGANIZATION)
        }

        return organization
    }
}
