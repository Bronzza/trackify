package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Budget
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface BudgetRepository : JpaRepository<Budget, Long> {

    fun findByOrganizationId(orgId: Long): List<Budget>

    fun findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Budget>
    fun findByOrganizationIdAndIdIn(orgId: Long, ids: List<Long>): List<Budget>

    fun existsByOrganizationIdAndName(orgId: Long, name: String): Boolean
}
