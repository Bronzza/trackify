package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping
import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMappingId
import com.bananaleaf.childcare.trackify.model.entity.User
import org.springframework.data.jpa.repository.JpaRepository

interface OrganizationUserMappingRepository : JpaRepository<OrganizationUserMapping, OrganizationUserMappingId> {
    fun findByUser(user: User): List<OrganizationUserMapping>
    fun findByOrganization(organization: Organization): List<OrganizationUserMapping>
}
