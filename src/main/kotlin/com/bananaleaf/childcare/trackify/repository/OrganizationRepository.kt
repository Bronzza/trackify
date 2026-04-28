package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.*

@Repository
interface OrganizationRepository : JpaRepository<Organization, Long> {
    fun findOrganizationByName(name: String): Optional<Organization>

    @Query("SELECT o FROM Organization o WHERE o.id = :orgId AND EXISTS (SELECT m FROM OrganizationUserMapping m WHERE m.organization.id = :orgId AND m.user.id = :userId)")
    fun findByIdAndMember(
        @Param("orgId") orgId: Long,
        @Param("userId") userId: Long
    ): Optional<Organization>

    fun existsByNameAndType(name: String, type: OrganizationType): Boolean
}
