package com.bananaleaf.childcare.trackify.model.dto.report

import com.bananaleaf.childcare.trackify.model.enums.ComparisonPeriod
import com.bananaleaf.childcare.trackify.model.enums.GroupByType
import com.bananaleaf.childcare.trackify.model.enums.ReportTransactionType
import jakarta.validation.constraints.Max
import jakarta.validation.constraints.Min
import jakarta.validation.constraints.NotNull
import java.time.LocalDate

data class AggregatedReportRequestDTO(
    @field:NotNull val startDate: LocalDate,
    @field:NotNull val endDate: LocalDate,
    val groupBy: GroupByType = GroupByType.CATEGORY,
    val transactionType: ReportTransactionType = ReportTransactionType.ALL,
    @field:Min(1) @field:Max(50) val topN: Int? = null,
    val categoryIds: List<Long> = emptyList(),
    val accountIds: List<Long> = emptyList(),
    val tagIds: List<Long> = emptyList(),
    val compareWith: ComparisonPeriod? = null,
    val comparePeriodStart: LocalDate? = null,
    val comparePeriodEnd: LocalDate? = null
)
