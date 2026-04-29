package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Category
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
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
        if (categoryRepository.existsByOrganizationId(org.id!!)) return

        data class Def(val name: String, val children: List<String> = emptyList())

        val now = LocalDateTime.now()

        fun newCategory(name: String, type: CategoryType, parent: Category? = null) = Category(
            organization = org, name = name, type = type, parentCategory = parent,
            createdBy = createdBy, updatedBy = createdBy, createdAt = now, updatedAt = now
        )

        fun seedGroup(defs: List<Def>, type: CategoryType) {
            defs.forEach { def ->
                val parent = categoryRepository.save(newCategory(def.name, type))
                if (def.children.isNotEmpty()) {
                    categoryRepository.saveAll(def.children.map { newCategory(it, type, parent) })
                }
            }
        }

        when (org.type) {
            OrganizationType.PERSONAL -> {
                seedGroup(listOf(
                    Def("Salary",        listOf("Base Salary", "Bonus")),
                    Def("Freelance"),
                    Def("Investment",    listOf("Dividends", "Interest", "Capital Gains")),
                    Def("Other Income")
                ), CategoryType.INCOME)
                seedGroup(listOf(
                    Def("Housing",          listOf("Rent", "Utilities", "Maintenance")),
                    Def("Food & Groceries", listOf("Groceries", "Dining Out")),
                    Def("Transport",        listOf("Fuel", "Public Transport", "Taxi")),
                    Def("Healthcare",       listOf("Doctor", "Medicine")),
                    Def("Entertainment",    listOf("Movies", "Subscriptions")),
                    Def("Education"),
                    Def("Shopping",         listOf("Clothes", "Electronics")),
                    Def("Other Expense")
                ), CategoryType.EXPENSE)
            }
            OrganizationType.SHARED -> {
                seedGroup(listOf(
                    Def("Revenue",          listOf("Product Sales", "Service Revenue", "Subscription Revenue", "Licensing")),
                    Def("Other Income",     listOf("Grants", "Sponsorships", "Donations")),
                    Def("Financial Income", listOf("Interest Income", "Investment Income"))
                ), CategoryType.INCOME)
                seedGroup(listOf(
                    Def("Payroll & Compensation", listOf("Salaries", "Bonuses", "Contractor Payments", "Employee Benefits")),
                    Def("Operations",             listOf("Office Supplies", "Software & SaaS", "Equipment", "Maintenance")),
                    Def("Marketing & Sales",      listOf("Advertising", "Marketing Tools", "Events", "Promotions")),
                    Def("Facilities",             listOf("Rent", "Utilities", "Internet")),
                    Def("Professional Services",  listOf("Legal", "Accounting", "Consulting")),
                    Def("Travel & Transport",     listOf("Business Travel", "Accommodation", "Transport")),
                    Def("Financial Expenses",     listOf("Bank Fees", "Loan Interest", "Taxes")),
                    Def("IT & Infrastructure",    listOf("Hosting & Cloud", "Domains", "Security")),
                    Def("Miscellaneous",          listOf("General Expenses"))
                ), CategoryType.EXPENSE)
            }
        }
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
