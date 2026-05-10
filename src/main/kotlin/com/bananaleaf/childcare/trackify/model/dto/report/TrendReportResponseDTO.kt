package com.bananaleaf.childcare.trackify.model.dto.report

import com.bananaleaf.childcare.trackify.model.enums.TrendInterval
import com.bananaleaf.childcare.trackify.model.enums.TrendMetric
import java.math.BigDecimal
import java.time.LocalDate

data class TrendPointDTO(
    val date: LocalDate,
    val amount: BigDecimal,
    val chartPoint: ReportDataPointDTO
)

data class TrendSeriesDTO(
    val metric: TrendMetric,
    val points: List<TrendPointDTO>
)

data class TrendReportResponseDTO(
    val organizationId: Long,
    val dateRange: DateRangeDTO,
    val interval: TrendInterval,
    val series: List<TrendSeriesDTO>,
    val comparisonSeries: List<TrendSeriesDTO>?
)
