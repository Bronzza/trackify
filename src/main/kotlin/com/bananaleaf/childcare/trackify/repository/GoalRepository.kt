package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Goal
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface GoalRepository : JpaRepository<Goal, Long> {

    fun findByOrganizationId(orgId: Long): List<Goal>

    fun findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Goal>

    fun existsByOrganizationIdAndName(orgId: Long, name: String): Boolean
}
