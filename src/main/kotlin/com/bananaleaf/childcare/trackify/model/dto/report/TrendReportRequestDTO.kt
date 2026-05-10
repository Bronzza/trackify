package com.bananaleaf.childcare.trackify.model.dto.report

import com.bananaleaf.childcare.trackify.model.enums.ComparisonPeriod
import com.bananaleaf.childcare.trackify.model.enums.GroupByType
import com.bananaleaf.childcare.trackify.model.enums.TrendInterval
import com.bananaleaf.childcare.trackify.model.enums.TrendMetric
import jakarta.validation.constraints.NotEmpty
import jakarta.validation.constraints.NotNull
import jakarta.validation.constraints.Size
import java.time.LocalDate

data class TrendReportRequestDTO(
    @field:NotNull val startDate: LocalDate,
    @field:NotNull val endDate: LocalDate,
    @field:NotNull val interval: TrendInterval,
    @field:NotEmpty @field:Size(max = 3) val metrics: List<TrendMetric>,
    val trendGroupBy: GroupByType = GroupByType.NONE,
    val categoryId: Long? = null,
    val compareWith: ComparisonPeriod? = null,
    val comparePeriodStart: LocalDate? = null,
    val comparePeriodEnd: LocalDate? = null
)
