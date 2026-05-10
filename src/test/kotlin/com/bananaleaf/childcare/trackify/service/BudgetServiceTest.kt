package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.dto.budget.BudgetCategoryRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.budget.CreateBudgetRequestDTO
import com.bananaleaf.childcare.trackify.model.entity.Budget
import com.bananaleaf.childcare.trackify.model.entity.BudgetCategoryMapping
import com.bananaleaf.childcare.trackify.model.entity.Category
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.BudgetPeriodType
import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.repository.BudgetCategoryMappingRepository
import com.bananaleaf.childcare.trackify.repository.BudgetRepository
import com.bananaleaf.childcare.trackify.repository.CategoryRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import mybatismappers.BudgetDaoMapper
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class BudgetServiceTest {

    @Mock lateinit var budgetRepository: BudgetRepository
    @Mock lateinit var budgetCategoryMappingRepository: BudgetCategoryMappingRepository
    @Mock lateinit var categoryRepository: CategoryRepository
    @Mock lateinit var organizationRepository: OrganizationRepository
    @Mock lateinit var organizationUserMappingRepository: OrganizationUserMappingRepository
    @Mock lateinit var organizationSecurityService: OrganizationSecurityService
    @Mock lateinit var budgetDaoMapper: BudgetDaoMapper

    @InjectMocks lateinit var budgetService: BudgetService

    private val user = User(id = 1L, email = "user@example.com", passwordHash = "hash",
        displayName = "User", role = "ROLE_USER", authProvider = AuthProvider.EMAIL)
    private val org = Organization(id = 10L, name = "Test Org", type = OrganizationType.SHARED,
        createdBy = user, updatedBy = user)
    private val ORG_ID = org.id!!
    private val today = LocalDate.now()

    private fun stubMember() =
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(10L, 1L)).thenReturn(true)

    private fun category(id: Long, name: String) = Category(
        id = id, organization = org, name = name, type = CategoryType.EXPENSE,
        createdBy = user, updatedBy = user
    )

    private fun budget(id: Long = 1L) = Budget(
        id = id, organization = org, name = "Monthly Expenses",
        budgetAmount = BigDecimal("500.00"), startDate = today, endDate = today.plusMonths(1),
        createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
    )

    // ── createBudget ──────────────────────────────────────────────────────────

    @Test
    fun `createBudget_shouldSaveBudgetAndCreateTwoMappings_whenTwoCategoryIdsProvided`() {
        stubMember()
        whenever(budgetRepository.existsByOrganizationIdAndName(10L, "Monthly Expenses")).thenReturn(false)
        whenever(organizationRepository.findById(10L)).thenReturn(Optional.of(org))
        val cat1 = category(1L, "Food")
        val cat2 = category(2L, "Transport")
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(cat1))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 2L)).thenReturn(Optional.of(cat2))
        whenever(budgetRepository.save(any<Budget>())).thenAnswer { it.arguments[0] as Budget }
        whenever(budgetCategoryMappingRepository.save(any<BudgetCategoryMapping>())).thenAnswer { it.arguments[0] as BudgetCategoryMapping }

        budgetService.createBudget(
            10L,
            CreateBudgetRequestDTO("Monthly Expenses", BigDecimal("500.00"), BudgetPeriodType.MONTHLY, today, today.plusMonths(1), listOf(1L, 2L)),
            user
        )

        verify(budgetRepository).save(any<Budget>())
        verify(budgetCategoryMappingRepository, times(2)).save(any<BudgetCategoryMapping>())
    }

    @Test
    fun `createBudget_shouldThrowValidationException_whenCategoryIdsIsEmpty`() {
        stubMember()

        assertThrows<ValidationException> {
            budgetService.createBudget(
                10L,
                CreateBudgetRequestDTO("Empty Budget", BigDecimal("100.00"), BudgetPeriodType.MONTHLY, today, null, emptyList()),
                user
            )
        }
    }

    @Test
    fun `createBudget_shouldThrowConflictException_whenNameAlreadyExistsInOrg`() {
        stubMember()
        whenever(budgetRepository.existsByOrganizationIdAndName(10L, "Monthly Expenses")).thenReturn(true)

        assertThrows<ConflictException> {
            budgetService.createBudget(
                10L,
                CreateBudgetRequestDTO("Monthly Expenses", BigDecimal("500.00"), BudgetPeriodType.MONTHLY, today, null, listOf(1L)),
                user
            )
        }
    }

    @Test
    fun `createBudget_shouldThrowValidationException_whenStartDateIsAfterEndDate`() {
        stubMember()

        assertThrows<ValidationException> {
            budgetService.createBudget(
                10L,
                CreateBudgetRequestDTO("Bad Dates", BigDecimal("100.00"), BudgetPeriodType.MONTHLY, today.plusDays(5), today, listOf(1L)),
                user
            )
        }
    }

    @Test
    fun `createBudget_shouldThrowNotFoundException_whenCategoryDoesNotBelongToOrg`() {
        stubMember()
        whenever(budgetRepository.existsByOrganizationIdAndName(10L, "Budget")).thenReturn(false)
        whenever(organizationRepository.findById(10L)).thenReturn(Optional.of(org))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 99L)).thenReturn(Optional.empty())

        assertThrows<NotFoundException> {
            budgetService.createBudget(
                10L,
                CreateBudgetRequestDTO("Budget", BigDecimal("100.00"), BudgetPeriodType.MONTHLY, today, null, listOf(99L)),
                user
            )
        }
    }

    // ── computeCurrentSpending ────────────────────────────────────────────────

    @Test
    fun `computeCurrentSpending_shouldReturnValueFromMapper_withCorrectParams`() {
        val start = LocalDate.of(2026, 1, 1)
        val end = LocalDate.of(2026, 1, 31)
        whenever(budgetDaoMapper.selectBudgetSpending(1L, ORG_ID, start, end)).thenReturn(BigDecimal("250.00"))

        val result = budgetService.computeCurrentSpending(1L, ORG_ID, start, end)

        assertThat(result).isEqualByComparingTo(BigDecimal("250.00"))
        verify(budgetDaoMapper).selectBudgetSpending(1L, ORG_ID, start, end)
    }

    @Test
    fun `computeCurrentSpending_shouldReturnZero_whenMapperReturnsNull`() {
        val start = LocalDate.of(2026, 1, 1)
        val end = LocalDate.of(2026, 1, 31)
        whenever(budgetDaoMapper.selectBudgetSpending(1L, ORG_ID, start, end)).thenReturn(null)

        val result = budgetService.computeCurrentSpending(1L, ORG_ID, start, end)

        assertThat(result).isEqualByComparingTo(BigDecimal.ZERO)
    }

    // ── addCategoryToBudget ───────────────────────────────────────────────────

    @Test
    fun `addCategoryToBudget_shouldThrowConflictException_whenMappingAlreadyExists`() {
        stubMember()
        val budget = budget()
        val cat = category(1L, "Food")
        whenever(budgetRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(budget))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(cat))
        whenever(budgetCategoryMappingRepository.findByBudgetIdAndCategoryId(1L, 1L)).thenReturn(
            Optional.of(BudgetCategoryMapping(budget = budget, category = cat))
        )

        assertThrows<ConflictException> {
            budgetService.addCategoryToBudget(10L, 1L, BudgetCategoryRequestDTO(1L), user)
        }
    }

    @Test
    fun `addCategoryToBudget_shouldThrowNotFoundException_whenCategoryNotInOrg`() {
        stubMember()
        val budget = budget()
        whenever(budgetRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(budget))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 99L)).thenReturn(Optional.empty())

        assertThrows<NotFoundException> {
            budgetService.addCategoryToBudget(10L, 1L, BudgetCategoryRequestDTO(99L), user)
        }
    }

    @Test
    fun `addCategoryToBudget_shouldSaveMapping_whenValid`() {
        stubMember()
        val budget = budget()
        val cat = category(2L, "Transport")
        whenever(budgetRepository.findByOrganizationIdAndId(10L, 1L)).thenReturn(Optional.of(budget))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 2L)).thenReturn(Optional.of(cat))
        whenever(budgetCategoryMappingRepository.findByBudgetIdAndCategoryId(1L, 2L)).thenReturn(Optional.empty())
        whenever(budgetCategoryMappingRepository.save(any<BudgetCategoryMapping>())).thenAnswer { it.arguments[0] as BudgetCategoryMapping }

        budgetService.addCategoryToBudget(10L, 1L, BudgetCategoryRequestDTO(2L), user)

        val captor = argumentCaptor<BudgetCategoryMapping>()
        verify(budgetCategoryMappingRepository).save(captor.capture())
        assertThat(captor.firstValue.category.id).isEqualTo(2L)
    }
}
