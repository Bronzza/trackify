package com.bananaleaf.childcare.trackify.model.dto.category

import com.bananaleaf.childcare.trackify.model.entity.Category
import com.bananaleaf.childcare.trackify.model.enums.CategoryType

data class CategoryResponseDTO(
    val id: Long,
    val name: String,
    val type: CategoryType,
    val parentCategoryId: Long?,
    val children: MutableList<CategoryResponseDTO> = mutableListOf()
)

fun Category.toResponseDTO() = CategoryResponseDTO(
    id = id!!,
    name = name,
    type = type,
    parentCategoryId = parentCategory?.id
)

fun buildCategoryTree(categories: List<Category>): List<CategoryResponseDTO> {
    val dtoMap = categories.associate { it.id!! to it.toResponseDTO() }
    val roots = mutableListOf<CategoryResponseDTO>()
    categories.forEach { cat ->
        val dto = dtoMap[cat.id!!]!!
        val parentId = cat.parentCategory?.id
        if (parentId == null) {
            roots.add(dto)
        } else {
            dtoMap[parentId]?.children?.add(dto)
        }
    }
    return roots
}
