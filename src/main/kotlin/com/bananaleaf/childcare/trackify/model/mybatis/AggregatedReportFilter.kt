package com.bananaleaf.childcare.trackify.model.mybatis

import com.bananaleaf.childcare.trackify.model.enums.GroupByType
import com.bananaleaf.childcare.trackify.model.enums.ReportTransactionType
import java.time.LocalDate

data class AggregatedReportFilter(
    val orgId: Long,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val groupBy: GroupByType,
    val transactionType: ReportTransactionType?,
    val accountIds: List<Long>?,
    val categoryIds: List<Long>?,
    val tagIds: List<Long>?
) {
    val endDateExclusive: LocalDate get() = endDate.plusDays(1)
}
