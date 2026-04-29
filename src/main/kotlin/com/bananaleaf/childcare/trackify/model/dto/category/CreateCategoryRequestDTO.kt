package com.bananaleaf.childcare.trackify.model.dto.category

import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import jakarta.validation.constraints.NotBlank
import jakarta.validation.constraints.NotNull

data class CreateCategoryRequestDTO(
    @field:NotBlank val name: String,
    @field:NotNull val type: CategoryType,
    val parentCategoryId: Long? = null
)
