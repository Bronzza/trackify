package com.bananaleaf.childcare.trackify.model.dto.organization

import com.bananaleaf.childcare.trackify.model.entity.OrganizationUserMapping
import java.sql.Timestamp

data class MemberResponseDTO(
    val userId: Long,
    val displayName: String,
    val email: String,
    val role: String,
    val joinedAt: Timestamp
)

fun OrganizationUserMapping.toMemberResponseDTO() = MemberResponseDTO(
    userId = user.id!!,
    displayName = user.displayName,
    email = user.email,
    role = role.name,
    joinedAt = joinedAt
)
