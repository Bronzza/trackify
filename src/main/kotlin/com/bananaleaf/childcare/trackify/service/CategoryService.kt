package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Category
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import com.bananaleaf.childcare.trackify.repository.CategoryRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import org.slf4j.LoggerFactory
import org.springframework.stereotype.Service
import java.time.LocalDateTime

@Service
class CategoryService(
    private val categoryRepository: CategoryRepository,
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository
) {

    private val log = LoggerFactory.getLogger(javaClass)

    fun createCategory(
        orgId: Long,
        name: String,
        type: CategoryType,
        parentCategoryId: Long?,
        currentUser: User
    ): Category {
        requireMembership(orgId, currentUser)
        if (categoryRepository.existsByOrganizationIdAndName(orgId, name)) {
            throw ConflictException("A category named '$name' already exists in this organization")
        }
        val org = organizationRepository.findById(orgId)
            .orElseThrow { NotFoundException("Organization not found") }
        val parent = resolveParent(orgId, parentCategoryId, type)
        val now = LocalDateTime.now()
        return categoryRepository.save(
            Category(
                organization = org,
                name = name,
                type = type,
                parentCategory = parent,
                createdBy = currentUser,
                updatedBy = currentUser,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    fun listCategories(orgId: Long, type: CategoryType?, currentUser: User): List<Category> {
        requireMembership(orgId, currentUser)
        return if (type != null) {
            categoryRepository.findByOrganizationIdAndType(orgId, type)
        } else {
            categoryRepository.findByOrganizationId(orgId)
        }
    }

    fun getCategoryById(orgId: Long, id: Long, currentUser: User): Category {
        requireMembership(orgId, currentUser)
        return categoryRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Category not found") }
    }

    fun updateCategory(
        orgId: Long,
        id: Long,
        name: String?,
        parentCategoryId: Long?,
        currentUser: User
    ): Category {
        requireMembership(orgId, currentUser)
        val category = categoryRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Category not found") }

        if (name != null && name != category.name) {
            if (categoryRepository.existsByOrganizationIdAndNameAndIdNot(orgId, name, id)) {
                throw ConflictException("A category named '$name' already exists in this organization")
            }
            category.name = name
        }

        if (parentCategoryId != null) {
            if (parentCategoryId == id) throw ValidationException("Category cannot be its own parent")
            val newParent = categoryRepository.findByOrganizationIdAndId(orgId, parentCategoryId)
                .orElseThrow { ValidationException("Parent category not found in this organization") }
            if (newParent.type != category.type) {
                throw ValidationException("Parent category must have the same type as the child")
            }
            if (isDescendant(ancestor = category, candidate = newParent)) {
                throw ValidationException("Cannot set a descendant as parent — would create a cycle")
            }
            category.parentCategory = newParent
        }

        category.updatedBy = currentUser
        category.updatedAt = LocalDateTime.now()
        return categoryRepository.save(category)
    }

    fun deleteCategory(orgId: Long, id: Long, currentUser: User) {
        requireMembership(orgId, currentUser)
        val category = categoryRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Category not found") }

        // Transaction reference guard deferred to Phase 6 (TransactionRepository not yet available).
        log.warn("Deleting category '${category.name}' (id=$id) without transaction reference guard — enable in Phase 6.")

        categoryRepository.delete(category)
    }

    fun seedDefaultCategories(org: Organization, createdBy: User) {
        val now = LocalDateTime.now()
        val incomeNames = listOf("Salary", "Freelance", "Investment", "Other Income")
        val expenseNames = listOf(
            "Food & Groceries", "Transport", "Housing",
            "Entertainment", "Healthcare", "Education", "Other Expense"
        )

        val categories = incomeNames.map { name ->
            Category(
                organization = org, name = name, type = CategoryType.INCOME,
                createdBy = createdBy, updatedBy = createdBy,
                createdAt = now, updatedAt = now
            )
        } + expenseNames.map { name ->
            Category(
                organization = org, name = name, type = CategoryType.EXPENSE,
                createdBy = createdBy, updatedBy = createdBy,
                createdAt = now, updatedAt = now
            )
        }
        categoryRepository.saveAll(categories)
    }

    private fun resolveParent(orgId: Long, parentCategoryId: Long?, type: CategoryType): Category? {
        parentCategoryId ?: return null
        val parent = categoryRepository.findByOrganizationIdAndId(orgId, parentCategoryId)
            .orElseThrow { ValidationException("Parent category not found in this organization") }
        if (parent.type != type) throw ValidationException("Parent category must have the same type")
        return parent
    }

    private fun isDescendant(ancestor: Category, candidate: Category): Boolean {
        var current: Category? = candidate
        while (current != null) {
            if (current.id == ancestor.id) return true
            current = current.parentCategory
        }
        return false
    }

    private fun requireMembership(orgId: Long, currentUser: User) {
        if (!organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException("Access denied to this organization")
        }
    }
}
