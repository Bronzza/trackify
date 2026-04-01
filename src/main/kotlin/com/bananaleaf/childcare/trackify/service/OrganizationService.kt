package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.UserRepository
import org.springframework.stereotype.Service

@Service
class OrganizationService(
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository,
    private val userRepository: UserRepository

) {
    fun createOrganizationWithOwner(name: String, owner: User): Organization {
        val org = Organization(
            name = name,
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
        val user = userRepository.findByEmail(userEmail).orElseThrow()
        val org = organizationRepository.findOrganizationByName(orgName).orElseThrow()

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
}
