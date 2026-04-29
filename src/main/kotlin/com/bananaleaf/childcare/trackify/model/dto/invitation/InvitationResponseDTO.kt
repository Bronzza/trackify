package com.bananaleaf.childcare.trackify.model.dto.invitation

import com.bananaleaf.childcare.trackify.model.entity.Invitation
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.enums.InvitationStatus
import java.time.LocalDateTime

data class InvitationResponseDTO(
    val invitationId: Long,
    val email: String,
    val role: OrganizationRole,
    val status: InvitationStatus,
    val expiresAt: LocalDateTime
)

fun Invitation.toResponseDTO() = InvitationResponseDTO(
    invitationId = id!!,
    email = email,
    role = role,
    status = status,
    expiresAt = expiresAt
)
