package com.bananaleaf.childcare.trackify.model.dto.report

import com.bananaleaf.childcare.trackify.model.enums.TrendMetric

data class TrendSeriesDTO(
    val metric: TrendMetric,
    val points: List<TrendPointDTO>
)
