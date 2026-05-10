package com.bananaleaf.childcare.trackify.model.dto.report

import com.bananaleaf.childcare.trackify.model.enums.TrendMetric

data class TrendSeriesDTO(
    val metric: TrendMetric,
    val groupId: Long?,
    val groupLabel: String?,
    val points: List<TrendPointDTO>
)
