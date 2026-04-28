package com.bananaleaf.childcare.trackify.model.dto.organization

import java.sql.Timestamp

data class MemberResponseDTO(
    val userId: Long,
    val displayName: String,
    val email: String,
    val role: String,
    val joinedAt: Timestamp
)
