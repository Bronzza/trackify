package com.bananaleaf.childcare.trackify.model.dto.report

data class BudgetReportResponseDTO(
    val organizationId: Long,
    val budgets: List<BudgetProgressDTO>
)
