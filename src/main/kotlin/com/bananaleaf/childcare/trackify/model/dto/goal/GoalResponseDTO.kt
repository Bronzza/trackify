package com.bananaleaf.childcare.trackify.model.dto.goal

import com.bananaleaf.childcare.trackify.model.entity.Goal
import com.bananaleaf.childcare.trackify.model.enums.GoalStatus
import java.math.BigDecimal
import java.time.LocalDate

data class GoalResponseDTO(
    val id: Long,
    val name: String,
    val targetAmount: BigDecimal,
    val targetDate: LocalDate?,
    val currentSavedAmount: BigDecimal,
    val status: GoalStatus
)

fun Goal.toResponseDTO(currentSavedAmount: BigDecimal, status: GoalStatus) = GoalResponseDTO(
    id = id!!,
    name = name,
    targetAmount = targetAmount,
    targetDate = targetDate,
    currentSavedAmount = currentSavedAmount,
    status = status
)
