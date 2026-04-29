package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Invitation
import com.bananaleaf.childcare.trackify.model.enums.InvitationStatus
import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional

interface InvitationRepository : JpaRepository<Invitation, Long> {
    fun findByToken(token: String): Optional<Invitation>
    fun findByOrganizationId(orgId: Long): List<Invitation>
    fun existsByOrganizationIdAndEmailAndStatus(orgId: Long, email: String, status: InvitationStatus): Boolean
    fun findByEmailAndStatus(email: String, status: InvitationStatus): List<Invitation>
}
