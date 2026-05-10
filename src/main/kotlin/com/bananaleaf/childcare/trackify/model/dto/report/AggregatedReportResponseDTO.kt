package com.bananaleaf.childcare.trackify.model.dto.report

import java.math.BigDecimal

data class AggregatedGroupDTO(
    val groupKey: String,
    val groupId: Long?,
    val amount: BigDecimal,
    val percentage: Double,
    val transactionCount: Int,
    val isOther: Boolean,
    val chartPoint: ReportDataPointDTO
)

data class AggregatedReportResponseDTO(
    val organizationId: Long,
    val dateRange: DateRangeDTO,
    val totalIncome: BigDecimal,
    val totalExpenses: BigDecimal,
    val netBalance: BigDecimal,
    val groups: List<AggregatedGroupDTO>,
    val totalsComparison: ComparisonValuesDTO?
)
