package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Budget
import com.bananaleaf.childcare.trackify.model.entity.BudgetCategoryMapping
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.dto.budget.BudgetCategoryRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.budget.CreateBudgetRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.budget.UpdateBudgetRequestDTO
import com.bananaleaf.childcare.trackify.repository.BudgetCategoryMappingRepository
import com.bananaleaf.childcare.trackify.repository.BudgetRepository
import com.bananaleaf.childcare.trackify.repository.CategoryRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.model.dto.budget.toResponseDTO
import mybatismappers.BudgetDaoMapper
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

@Service
class BudgetService(
    private val budgetRepository: BudgetRepository,
    private val budgetCategoryMappingRepository: BudgetCategoryMappingRepository,
    private val categoryRepository: CategoryRepository,
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository,
    private val organizationSecurityService: OrganizationSecurityService,
    private val budgetDaoMapper: BudgetDaoMapper
) {

    fun createBudget(
        orgId: Long,
        request: CreateBudgetRequestDTO,
        currentUser: User
    ): Budget {
        requireMembership(orgId, currentUser)

        val name = request.name
        val budgetAmount = request.budgetAmount
        val periodType = request.periodType
        val startDate = request.startDate
        val endDate = request.endDate
        val categoryIds = request.categoryIds

        validateCategoryIdsNotEmpty(categoryIds)
        validateDateRange(startDate, endDate)
        validateBudgetNameUnique(orgId, name)

        val org = organizationRepository.findById(orgId)
            .orElseThrow { NotFoundException(ErrorMessages.ORGANIZATION_NOT_FOUND) }

        val categories = categoryRepository.findByOrganizationIdAndIdIn(orgId, categoryIds)
        if (categories.size != categoryIds.size) {
            val found = categories.map { it.id }.toSet()
            val missing = categoryIds.first { it !in found }
            throw NotFoundException("Category $missing not found in organization")
        }

        val now = LocalDateTime.now()
        val budget = budgetRepository.save(
            Budget(
                organization = org,
                name = name,
                budgetAmount = budgetAmount,
                periodType = periodType,
                startDate = startDate,
                endDate = endDate,
                createdAt = now,
                updatedAt = now
            )
        )

        categories.forEach { category ->
            budgetCategoryMappingRepository.save(BudgetCategoryMapping(budget = budget, category = category))
        }

        return budget
    }

    fun listBudgets(orgId: Long, currentUser: User): List<Budget> {
        requireMembership(orgId, currentUser)
        return budgetRepository.findByOrganizationId(orgId)
    }

    fun getBudget(orgId: Long, id: Long, currentUser: User): Budget {
        requireMembership(orgId, currentUser)
        return budgetRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Budget not found") }
    }

    fun updateBudget(
        orgId: Long,
        id: Long,
        request: UpdateBudgetRequestDTO,
        currentUser: User
    ): Budget {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)

        val name = request.name
        val budgetAmount = request.budgetAmount
        val periodType = request.periodType
        val startDate = request.startDate
        val endDate = request.endDate

        val budget = budgetRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Budget not found") }

        validateBudgetNameChangeConflict(orgId, name, budget.name)

        val effectiveStart = startDate ?: budget.startDate
        val effectiveEnd = endDate ?: budget.endDate
        validateDateRange(effectiveStart, effectiveEnd)

        name?.let { budget.name = it }
        budgetAmount?.let { budget.budgetAmount = it }
        periodType?.let { budget.periodType = it }
        startDate?.let { budget.startDate = it }
        endDate?.let { budget.endDate = it }
        budget.updatedAt = LocalDateTime.now()

        return budgetRepository.save(budget)
    }

    fun deleteBudget(orgId: Long, id: Long, currentUser: User) {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        val budget = budgetRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Budget not found") }
        budgetRepository.delete(budget)
    }

    fun addCategoryToBudget(orgId: Long, budgetId: Long, request: BudgetCategoryRequestDTO, currentUser: User) {
        requireMembership(orgId, currentUser)

        val categoryId = request.categoryId

        val budget = budgetRepository.findByOrganizationIdAndId(orgId, budgetId)
            .orElseThrow { NotFoundException("Budget not found") }
        val category = categoryRepository.findByOrganizationIdAndId(orgId, categoryId)
            .orElseThrow { NotFoundException("Category not found in organization") }
        validateCategoryNotLinked(budgetId, categoryId)
        budgetCategoryMappingRepository.save(BudgetCategoryMapping(budget = budget, category = category))
    }

    fun removeCategoryFromBudget(orgId: Long, budgetId: Long, categoryId: Long, currentUser: User) {
        requireMembership(orgId, currentUser)
        budgetRepository.findByOrganizationIdAndId(orgId, budgetId)
            .orElseThrow { NotFoundException("Budget not found") }
        validateCategoryLinked(budgetId, categoryId)
        budgetCategoryMappingRepository.deleteByBudgetIdAndCategoryId(budgetId, categoryId)
    }

    fun computeCurrentSpending(budgetId: Long, orgId: Long, startDate: LocalDate, endDate: LocalDate): BigDecimal {
        return budgetDaoMapper.selectBudgetSpending(budgetId, orgId, startDate, endDate) ?: BigDecimal.ZERO
    }

    fun getCategoryIds(budgetId: Long): List<Long> {
        return budgetCategoryMappingRepository.findByBudgetId(budgetId).map { it.category.id!! }
    }

    fun toResponse(budget: Budget): com.bananaleaf.childcare.trackify.model.dto.budget.BudgetResponseDTO {
        val orgId = budget.organization.id!!
        val spending = computeCurrentSpending(budget.id!!, orgId, budget.startDate, budget.endDate ?: LocalDate.now())
        return budget.toResponseDTO(spending, getCategoryIds(budget.id!!))
    }

    fun findByOrgAndId(orgId: Long, budgetId: Long): Budget {
        return budgetRepository.findByOrganizationIdAndId(orgId, budgetId)
            .orElseThrow { NotFoundException("Budget not found in organization") }
    }

    private fun validateCategoryIdsNotEmpty(categoryIds: List<Long>) {
        if (categoryIds.isEmpty()) {
            throw ValidationException("Budget must have at least one category")
        }
    }

    private fun validateDateRange(startDate: LocalDate, endDate: LocalDate?) {
        if (endDate != null && startDate > endDate) {
            throw ValidationException("startDate must not be after endDate")
        }
    }

    private fun validateBudgetNameUnique(orgId: Long, name: String) {
        if (budgetRepository.existsByOrganizationIdAndName(orgId, name)) {
            throw ConflictException("Budget with this name already exists")
        }
    }

    private fun validateBudgetNameChangeConflict(orgId: Long, newName: String?, currentName: String) {
        if (newName != null && newName != currentName && budgetRepository.existsByOrganizationIdAndName(orgId, newName)) {
            throw ConflictException("Budget with this name already exists")
        }
    }

    private fun validateCategoryNotLinked(budgetId: Long, categoryId: Long) {
        if (budgetCategoryMappingRepository.findByBudgetIdAndCategoryId(budgetId, categoryId).isPresent) {
            throw ConflictException("Category is already linked to this budget")
        }
    }

    private fun validateCategoryLinked(budgetId: Long, categoryId: Long) {
        if (budgetCategoryMappingRepository.findByBudgetIdAndCategoryId(budgetId, categoryId).isEmpty) {
            throw NotFoundException("Category is not linked to this budget")
        }
    }

    private fun requireMembership(orgId: Long, currentUser: User) {
        if (!organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException(ErrorMessages.ACCESS_DENIED_TO_ORGANIZATION)
        }
    }
}
