package com.bananaleaf.childcare.trackify.model.dto.report

import java.math.BigDecimal
import java.time.LocalDate

data class TrendPointDTO(
    val date: LocalDate,
    val amount: BigDecimal,
    val chartPoint: ReportDataPointDTO
)
