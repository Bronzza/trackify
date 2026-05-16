package com.bananaleaf.childcare.trackify.model.mybatis

import com.bananaleaf.childcare.trackify.model.enums.GroupByType
import com.bananaleaf.childcare.trackify.model.enums.TrendInterval
import com.bananaleaf.childcare.trackify.model.enums.TrendMetric
import java.time.LocalDate

data class TrendReportFilter(
    val orgId: Long,
    val startDate: LocalDate,
    val endDate: LocalDate,
    val interval: TrendInterval,
    val transactionTypes: List<TrendMetric>,
    val categoryIds: List<Long>?,
    val trendGroupBy: GroupByType = GroupByType.NONE
) {
    val endDateExclusive: LocalDate get() = endDate.plusDays(1)
}
