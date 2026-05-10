package com.bananaleaf.childcare.trackify.model.dto.report

import com.bananaleaf.childcare.trackify.model.enums.TrendInterval

data class TrendReportResponseDTO(
    val organizationId: Long,
    val dateRange: DateRangeDTO,
    val interval: TrendInterval,
    val series: List<TrendSeriesDTO>,
    val comparisonSeries: List<TrendSeriesDTO>?
)
