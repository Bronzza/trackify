package com.bananaleaf.childcare.trackify.model.dto.report

import java.math.BigDecimal

data class ReportDataPointDTO(
    val label: String,
    val value: BigDecimal,
    val comparisonValue: BigDecimal?,
    val delta: BigDecimal?
)
