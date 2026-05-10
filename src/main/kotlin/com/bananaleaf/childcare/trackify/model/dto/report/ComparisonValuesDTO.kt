package com.bananaleaf.childcare.trackify.model.dto.report

import java.math.BigDecimal

data class ComparisonValuesDTO(
    val currentAmount: BigDecimal,
    val comparedAmount: BigDecimal,
    val deltaAmount: BigDecimal,
    val changePercentage: Double?
)
