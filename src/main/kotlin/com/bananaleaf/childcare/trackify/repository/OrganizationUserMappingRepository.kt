package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping
import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMappingId
import com.bananaleaf.childcare.trackify.model.entity.User
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import java.util.Optional

interface OrganizationUserMappingRepository : JpaRepository<OrganizationUserMapping, OrganizationUserMappingId> {
    fun findByUser(user: User): List<OrganizationUserMapping>
    fun findByOrganization(organization: Organization): List<OrganizationUserMapping>

    @Query("SELECT m FROM OrganizationUserMapping m WHERE m.organization.id = :orgId AND m.user.id = :userId")
    fun findByOrganizationIdAndUserId(
        @Param("orgId") orgId: Long,
        @Param("userId") userId: Long
    ): Optional<OrganizationUserMapping>

    @Query("SELECT m FROM OrganizationUserMapping m WHERE m.organization.id = :orgId")
    fun findByOrganizationId(@Param("orgId") orgId: Long): List<OrganizationUserMapping>

    @Query("SELECT COUNT(m) > 0 FROM OrganizationUserMapping m WHERE m.organization.id = :orgId AND m.user.id = :userId")
    fun existsByOrganizationIdAndUserId(
        @Param("orgId") orgId: Long,
        @Param("userId") userId: Long
    ): Boolean
}
