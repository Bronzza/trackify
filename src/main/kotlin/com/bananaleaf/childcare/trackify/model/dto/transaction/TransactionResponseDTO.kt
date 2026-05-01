package com.bananaleaf.childcare.trackify.model.dto.transaction

import com.bananaleaf.childcare.trackify.model.entity.Transaction
import com.bananaleaf.childcare.trackify.model.enums.TransactionType
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

data class TransactionResponseDTO(
    val id: Long,
    val accountId: Long,
    val type: TransactionType,
    val amount: BigDecimal,
    val currency: String?,
    val categoryId: Long?,
    val transferId: String?,
    val transactionDate: LocalDate,
    val description: String?,
    val tagIds: List<Long>,
    val isRecurringInstance: Boolean,
    val createdAt: LocalDateTime?
)

fun Transaction.toResponseDTO() = TransactionResponseDTO(
    id = id!!,
    accountId = account.id!!,
    type = type,
    amount = amount,
    currency = currency,
    categoryId = category?.id,
    transferId = transferId,
    transactionDate = transactionDate,
    description = description,
    tagIds = tags.mapNotNull { it.id },
    isRecurringInstance = isRecurringInstance,
    createdAt = createdAt
)
