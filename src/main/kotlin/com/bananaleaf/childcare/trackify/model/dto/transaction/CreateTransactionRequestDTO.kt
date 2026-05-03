package com.bananaleaf.childcare.trackify.model.dto.transaction

import com.bananaleaf.childcare.trackify.model.enums.TransactionType
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import java.math.BigDecimal
import java.time.LocalDate

data class CreateTransactionRequestDTO(
    @field:NotNull val accountId: Long,
    @field:NotNull val type: TransactionType,
    @field:NotNull @field:Positive val amount: BigDecimal,
    val categoryId: Long?,
    @field:NotNull val transactionDate: LocalDate,
    val description: String?,
    val tagIds: List<Long>?,
    val idempotencyKey: String?,
    val budgetId: Long? = null,
    val goalId: Long? = null
)
