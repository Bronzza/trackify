package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import org.springframework.stereotype.Service

@Service
class OrganizationSecurityService(
    private val organizationUserMappingRepository: OrganizationUserMappingRepository
) {

    fun requireRole(orgId: Long, userId: Long, minRole: OrganizationRole) {
        val userRole = getUserRole(orgId, userId)
        if (rank(userRole) < rank(minRole)) {
            throw AuthorizationException("This action requires ${minRole.name} role or higher")
        }
    }

    fun getUserRole(orgId: Long, userId: Long): OrganizationRole {
        val mapping = organizationUserMappingRepository.findByOrganizationIdAndUserId(orgId, userId)
            .orElseThrow { NotFoundException(ErrorMessages.USER_NOT_MEMBER_OF_ORGANIZATION) }
        return mapping.role
    }

    private fun rank(role: OrganizationRole): Int = when (role) {
        OrganizationRole.OWNER -> 2
        OrganizationRole.ADMIN -> 1
        OrganizationRole.MEMBER -> 0
    }
}
