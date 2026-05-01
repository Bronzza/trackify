package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Account
import jakarta.persistence.LockModeType
import org.springframework.data.jpa.repository.JpaRepository
import org.springframework.data.jpa.repository.Lock
import org.springframework.data.jpa.repository.Query
import org.springframework.data.repository.query.Param
import org.springframework.stereotype.Repository
import java.util.Optional

@Repository
interface AccountRepository : JpaRepository<Account, Long> {

    fun findByOrganizationId(orgId: Long): List<Account>

    fun findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Account>

    fun findByIdAndOrganizationId(id: Long, orgId: Long): Optional<Account>

    fun existsByOrganizationIdAndId(orgId: Long, id: Long): Boolean

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT a FROM Account a WHERE a.id = :id AND a.organization.id = :orgId")
    fun findByIdWithLockAndOrgId(@Param("id") id: Long, @Param("orgId") orgId: Long): Optional<Account>
}
