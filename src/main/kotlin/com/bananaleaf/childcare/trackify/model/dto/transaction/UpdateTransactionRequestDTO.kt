package com.bananaleaf.childcare.trackify.model.dto.transaction

import java.math.BigDecimal
import java.time.LocalDate

data class UpdateTransactionRequestDTO(
    val amount: BigDecimal?,
    val categoryId: Long?,
    val transactionDate: LocalDate?,
    val description: String?,
    val tagIds: List<Long>?,
    val budgetId: Long? = null,
    val goalId: Long? = null
)
