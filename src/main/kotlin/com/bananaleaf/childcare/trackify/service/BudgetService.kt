package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Budget
import com.bananaleaf.childcare.trackify.model.entity.BudgetCategoryMapping
import com.bananaleaf.childcare.trackify.model.entity.BudgetTransactionMapping
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.BudgetPeriodType
import com.bananaleaf.childcare.trackify.repository.BudgetCategoryMappingRepository
import com.bananaleaf.childcare.trackify.repository.BudgetRepository
import com.bananaleaf.childcare.trackify.repository.BudgetTransactionMappingRepository
import com.bananaleaf.childcare.trackify.repository.CategoryRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.TransactionRepository
import mybatismappers.BudgetMapper
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

@Service
class BudgetService(
    private val budgetRepository: BudgetRepository,
    private val budgetCategoryMappingRepository: BudgetCategoryMappingRepository,
    private val budgetTransactionMappingRepository: BudgetTransactionMappingRepository,
    private val categoryRepository: CategoryRepository,
    private val transactionRepository: TransactionRepository,
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository,
    private val organizationSecurityService: OrganizationSecurityService,
    private val budgetMapper: BudgetMapper
) {

    fun createBudget(
        orgId: Long,
        budgetAmount: BigDecimal,
        periodType: BudgetPeriodType?,
        startDate: LocalDate,
        endDate: LocalDate?,
        categoryIds: List<Long>,
        currentUser: User
    ): Budget {
        requireMembership(orgId, currentUser)
        if (endDate != null && startDate > endDate) {
            throw ValidationException("startDate must not be after endDate")
        }
        val org = organizationRepository.findById(orgId)
            .orElseThrow { NotFoundException(ErrorMessages.ORGANIZATION_NOT_FOUND) }

        validateCategoriesBelongToOrg(orgId, categoryIds)

        val now = LocalDateTime.now()
        val budget = budgetRepository.save(
            Budget(
                organization = org,
                budgetAmount = budgetAmount,
                periodType = periodType,
                startDate = startDate,
                endDate = endDate,
                createdAt = now,
                updatedAt = now
            )
        )

        categoryIds.forEach { categoryId ->
            val category = categoryRepository.findByOrganizationIdAndId(orgId, categoryId).get()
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
        budgetAmount: BigDecimal?,
        periodType: BudgetPeriodType?,
        startDate: LocalDate?,
        endDate: LocalDate?,
        currentUser: User
    ): Budget {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        val budget = budgetRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Budget not found") }

        val effectiveStart = startDate ?: budget.startDate
        val effectiveEnd = endDate ?: budget.endDate
        if (effectiveEnd != null && effectiveStart > effectiveEnd) {
            throw ValidationException("startDate must not be after endDate")
        }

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

    fun addCategoryToBudget(orgId: Long, budgetId: Long, categoryId: Long, currentUser: User) {
        requireMembership(orgId, currentUser)
        val budget = budgetRepository.findByOrganizationIdAndId(orgId, budgetId)
            .orElseThrow { NotFoundException("Budget not found") }
        val category = categoryRepository.findByOrganizationIdAndId(orgId, categoryId)
            .orElseThrow { NotFoundException("Category not found in organization") }
        if (budgetCategoryMappingRepository.findByBudgetIdAndCategoryId(budgetId, categoryId).isPresent) {
            throw ConflictException("Category is already linked to this budget")
        }
        budgetCategoryMappingRepository.save(BudgetCategoryMapping(budget = budget, category = category))
    }

    fun removeCategoryFromBudget(orgId: Long, budgetId: Long, categoryId: Long, currentUser: User) {
        requireMembership(orgId, currentUser)
        budgetRepository.findByOrganizationIdAndId(orgId, budgetId)
            .orElseThrow { NotFoundException("Budget not found") }
        if (budgetCategoryMappingRepository.findByBudgetIdAndCategoryId(budgetId, categoryId).isEmpty) {
            throw NotFoundException("Category is not linked to this budget")
        }
        budgetCategoryMappingRepository.deleteByBudgetIdAndCategoryId(budgetId, categoryId)
    }

    fun linkTransactionToBudget(orgId: Long, budgetId: Long, transactionId: Long, currentUser: User) {
        requireMembership(orgId, currentUser)
        val budget = budgetRepository.findByOrganizationIdAndId(orgId, budgetId)
            .orElseThrow { NotFoundException("Budget not found") }
        val transaction = transactionRepository.findByIdAndAccountOrganizationId(transactionId, orgId)
            .orElseThrow { NotFoundException("Transaction not found in organization") }
        if (budgetTransactionMappingRepository.findByBudgetIdAndTransactionId(budgetId, transactionId).isPresent) {
            throw ConflictException("Transaction is already linked to this budget")
        }
        budgetTransactionMappingRepository.save(BudgetTransactionMapping(budget = budget, transaction = transaction))
    }

    fun unlinkTransactionFromBudget(orgId: Long, budgetId: Long, transactionId: Long, currentUser: User) {
        requireMembership(orgId, currentUser)
        budgetRepository.findByOrganizationIdAndId(orgId, budgetId)
            .orElseThrow { NotFoundException("Budget not found") }
        if (budgetTransactionMappingRepository.findByBudgetIdAndTransactionId(budgetId, transactionId).isEmpty) {
            throw NotFoundException("Transaction is not linked to this budget")
        }
        budgetTransactionMappingRepository.deleteByBudgetIdAndTransactionId(budgetId, transactionId)
    }

    fun computeCurrentSpending(budgetId: Long, startDate: LocalDate, endDate: LocalDate): BigDecimal {
        return budgetMapper.selectBudgetSpending(budgetId, startDate, endDate) ?: BigDecimal.ZERO
    }

    fun getCategoryIds(budgetId: Long): List<Long> {
        return budgetCategoryMappingRepository.findByBudgetId(budgetId).map { it.category.id!! }
    }

    private fun requireMembership(orgId: Long, currentUser: User) {
        if (!organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException(ErrorMessages.ACCESS_DENIED_TO_ORGANIZATION)
        }
    }

    private fun validateCategoriesBelongToOrg(orgId: Long, categoryIds: List<Long>) {
        categoryIds.forEach { categoryId ->
            categoryRepository.findByOrganizationIdAndId(orgId, categoryId)
                .orElseThrow { NotFoundException("Category $categoryId not found in organization") }
        }
    }
}
