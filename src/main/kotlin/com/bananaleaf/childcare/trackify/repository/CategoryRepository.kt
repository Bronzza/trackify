package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Category
import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional

interface CategoryRepository : JpaRepository<Category, Long> {
    fun findByOrganizationIdAndParentCategoryIsNull(orgId: Long): List<Category>
    fun findByOrganizationId(orgId: Long): List<Category>
    fun findByOrganizationIdAndType(orgId: Long, type: CategoryType): List<Category>
    fun findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Category>
    fun findByOrganizationIdAndIdIn(orgId: Long, ids: List<Long>): List<Category>
    fun existsByOrganizationIdAndNameAndIdNot(orgId: Long, name: String, id: Long): Boolean
    fun existsByOrganizationIdAndName(orgId: Long, name: String): Boolean
    fun existsByOrganizationId(orgId: Long): Boolean
}
