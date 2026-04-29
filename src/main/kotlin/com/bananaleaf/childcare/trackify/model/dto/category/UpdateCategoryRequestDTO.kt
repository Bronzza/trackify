package com.bananaleaf.childcare.trackify.model.dto.category

data class UpdateCategoryRequestDTO(
    val name: String? = null,
    val parentCategoryId: Long? = null
)
