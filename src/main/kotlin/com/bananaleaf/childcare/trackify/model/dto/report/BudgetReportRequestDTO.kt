package com.bananaleaf.childcare.trackify.model.dto.report

data class BudgetReportRequestDTO(
    val budgetIds: List<Long>? = null,
    val categoryIds: List<Long>? = null
)
