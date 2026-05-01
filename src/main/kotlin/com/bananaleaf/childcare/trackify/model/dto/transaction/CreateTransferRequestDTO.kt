package com.bananaleaf.childcare.trackify.model.dto.transaction

import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Positive
import java.math.BigDecimal
import java.time.LocalDate

data class CreateTransferRequestDTO(
    @field:NotNull val fromAccountId: Long,
    @field:NotNull val toAccountId: Long,
    @field:NotNull @field:Positive val amount: BigDecimal,
    @field:NotNull val transactionDate: LocalDate,
    val description: String?
)
