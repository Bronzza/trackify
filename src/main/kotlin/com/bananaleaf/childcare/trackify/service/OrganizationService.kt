package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.UserRepository
import org.springframework.stereotype.Service

data class OrganizationWithRole(
    val organization: Organization,
    val role: OrganizationRole
)

@Service
class OrganizationService(
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository,
    private val userRepository: UserRepository,
    private val organizationSecurityService: OrganizationSecurityService,
    private val categoryService: CategoryService
) {

    fun createOrganizationWithOwner(name: String, owner: User, type: OrganizationType): Organization {
        val org = Organization(
            name = name,
            type = type,
            createdBy = owner,
            updatedBy = owner
        )
        val savedOrg = organizationRepository.save(org)

        val mapping = OrganizationUserMapping(
            organization = savedOrg,
            user = owner,
            role = OrganizationRole.OWNER
        )
        organizationUserMappingRepository.save(mapping)

        return savedOrg
    }

    fun addUserToOrganization(
        orgName: String,
        userEmail: String,
        role: OrganizationRole = OrganizationRole.MEMBER
    ): OrganizationUserMapping {
        val user = userRepository.findByEmail(userEmail)
            .orElseThrow { NotFoundException("User not found with email: $userEmail") }
        val org = organizationRepository.findOrganizationByName(orgName)
            .orElseThrow { NotFoundException("Organization not found with name: $orgName") }

        if (organizationUserMappingRepository.existsByOrganizationIdAndUserId(org.id!!, user.id!!)) {
            throw ConflictException("User '$userEmail' is already a member of organization '$orgName'")
        }

        val mapping = OrganizationUserMapping(
            organization = org,
            user = user,
            role = role
        )
        organizationUserMappingRepository.save(mapping)

        return mapping
    }

    fun getUserOrganizations(user: User): List<Organization> =
        organizationUserMappingRepository.findByUser(user).map { it.organization }

    fun createSharedOrganization(name: String, owner: User): OrganizationWithRole {
        if (name.isBlank()) throw ValidationException("Organization name must not be blank")
        if (organizationRepository.existsByNameAndType(name, OrganizationType.SHARED)) {
            throw ConflictException("A shared organization named '$name' already exists")
        }
        val org = createOrganizationWithOwner(name, owner, OrganizationType.SHARED)
        categoryService.seedDefaultCategories(org, owner)
        return OrganizationWithRole(org, OrganizationRole.OWNER)
    }

    fun getUserOrganizationsWithRole(user: User): List<OrganizationWithRole> =
        organizationUserMappingRepository.findByUser(user).map {
            OrganizationWithRole(it.organization, it.role)
        }

    fun getOrganizationById(orgId: Long, currentUser: User): Organization {
        val org = organizationRepository.findById(orgId)
            .orElseThrow { NotFoundException("Organization not found") }
        if (!organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException("Access denied to this organization")
        }
        return org
    }

    fun updateOrganization(orgId: Long, name: String, currentUser: User): Organization {
        val org = organizationRepository.findById(orgId)
            .orElseThrow { NotFoundException("Organization not found") }
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        if (name.isBlank()) throw ValidationException("Organization name must not be blank")
        org.name = name
        return organizationRepository.save(org)
    }

    fun getMembers(orgId: Long, currentUser: User): List<OrganizationUserMapping> {
        if (!organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException("Access denied to this organization")
        }
        return organizationUserMappingRepository.findByOrganizationId(orgId)
    }

    fun removeMember(orgId: Long, targetUserId: Long, currentUser: User) {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        val targetMapping = organizationUserMappingRepository.findByOrganizationIdAndUserId(orgId, targetUserId)
            .orElseThrow { NotFoundException("User is not a member of this organization") }
        if (targetMapping.role == OrganizationRole.OWNER) {
            throw ConflictException("Cannot remove the organization owner")
        }
        organizationUserMappingRepository.delete(targetMapping)
    }

    fun updateMemberRole(orgId: Long, targetUserId: Long, newRole: OrganizationRole, currentUser: User): OrganizationUserMapping {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.OWNER)
        val targetMapping = organizationUserMappingRepository.findByOrganizationIdAndUserId(orgId, targetUserId)
            .orElseThrow { NotFoundException("User is not a member of this organization") }
        targetMapping.role = newRole
        return organizationUserMappingRepository.save(targetMapping)
    }
}
