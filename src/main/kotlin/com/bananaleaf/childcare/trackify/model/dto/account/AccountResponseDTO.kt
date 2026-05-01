package com.bananaleaf.childcare.trackify.model.dto.account

import com.bananaleaf.childcare.trackify.model.entity.Account
import java.math.BigDecimal

data class AccountResponseDTO(
    val id: Long,
    val name: String,
    val balance: BigDecimal,
    val currency: String,
    val organizationId: Long
)

fun Account.toResponseDTO() = AccountResponseDTO(
    id = id!!,
    name = name,
    balance = balance,
    currency = currency,
    organizationId = organization.id!!
)
