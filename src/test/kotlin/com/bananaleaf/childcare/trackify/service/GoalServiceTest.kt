package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.model.dto.goal.CreateGoalRequestDTO
import com.bananaleaf.childcare.trackify.model.entity.Goal
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.GoalStatus
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.repository.GoalRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.TransactionRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.eq
import org.mockito.kotlin.whenever
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class GoalServiceTest {

    @Mock lateinit var goalRepository: GoalRepository
    @Mock lateinit var transactionRepository: TransactionRepository
    @Mock lateinit var organizationRepository: OrganizationRepository
    @Mock lateinit var organizationUserMappingRepository: OrganizationUserMappingRepository
    @Mock lateinit var organizationSecurityService: OrganizationSecurityService

    @InjectMocks lateinit var goalService: GoalService

    private val user = User(id = 1L, email = "user@example.com", passwordHash = "hash",
        displayName = "User", role = "ROLE_USER", authProvider = AuthProvider.EMAIL)
    private val org = Organization(id = 10L, name = "Test Org", type = OrganizationType.SHARED,
        createdBy = user, updatedBy = user)
    private val today = LocalDate.now()

    private fun stubMember() =
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(10L, 1L)).thenReturn(true)

    private fun goal(targetAmount: BigDecimal, targetDate: LocalDate? = null) = Goal(
        id = 1L, organization = org, name = "Vacation Fund",
        targetAmount = targetAmount, targetDate = targetDate,
        createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
    )

    // ── createGoal ────────────────────────────────────────────────────────────

    @Test
    fun `createGoal_shouldThrowConflictException_whenNameAlreadyExistsInOrg`() {
        stubMember()
        whenever(goalRepository.existsByOrganizationIdAndName(10L, "Vacation Fund")).thenReturn(true)

        assertThrows<ConflictException> {
            goalService.createGoal(10L, CreateGoalRequestDTO("Vacation Fund", BigDecimal("1000.00")), user)
        }
    }

    @Test
    fun `createGoal_shouldSaveGoal_whenValid`() {
        stubMember()
        whenever(goalRepository.existsByOrganizationIdAndName(10L, "Vacation Fund")).thenReturn(false)
        whenever(organizationRepository.findById(10L)).thenReturn(Optional.of(org))
        whenever(goalRepository.save(any<Goal>())).thenAnswer { it.arguments[0] as Goal }

        val result = goalService.createGoal(
            10L,
            CreateGoalRequestDTO("Vacation Fund", BigDecimal("1000.00"), today.plusMonths(6)),
            user
        )

        assertThat(result.name).isEqualTo("Vacation Fund")
        assertThat(result.targetAmount).isEqualByComparingTo(BigDecimal("1000.00"))
    }

    // ── computeCurrentSavedAmount ─────────────────────────────────────────────

    @Test
    fun `computeCurrentSavedAmount_shouldReturnSumFromRepository`() {
        whenever(transactionRepository.sumAmountByGoalIdAndTypes(eq(1L), any())).thenReturn(BigDecimal("350.00"))

        val result = goalService.computeCurrentSavedAmount(1L)

        assertThat(result).isEqualByComparingTo(BigDecimal("350.00"))
    }

    @Test
    fun `computeCurrentSavedAmount_shouldReturnZero_whenRepositoryReturnsNull`() {
        whenever(transactionRepository.sumAmountByGoalIdAndTypes(eq(1L), any())).thenReturn(null)

        val result = goalService.computeCurrentSavedAmount(1L)

        assertThat(result).isEqualByComparingTo(BigDecimal.ZERO)
    }

    // ── computeGoalStatus — pure function, no mocks needed ───────────────────

    @Test
    fun `computeGoalStatus_shouldReturnACHIEVED_whenSavedAmountEqualsTarget`() {
        val goal = goal(targetAmount = BigDecimal("1000.00"), targetDate = today.plusMonths(3))

        val status = goalService.computeGoalStatus(goal, BigDecimal("1000.00"))

        assertThat(status).isEqualTo(GoalStatus.ACHIEVED)
    }

    @Test
    fun `computeGoalStatus_shouldReturnACHIEVED_whenSavedAmountExceedsTarget`() {
        val goal = goal(targetAmount = BigDecimal("1000.00"), targetDate = today.plusMonths(3))

        val status = goalService.computeGoalStatus(goal, BigDecimal("1200.00"))

        assertThat(status).isEqualTo(GoalStatus.ACHIEVED)
    }

    @Test
    fun `computeGoalStatus_shouldReturnEXPIRED_whenDeadlinePassedAndTargetNotReached`() {
        val goal = goal(targetAmount = BigDecimal("1000.00"), targetDate = today.minusDays(1))

        val status = goalService.computeGoalStatus(goal, BigDecimal("500.00"))

        assertThat(status).isEqualTo(GoalStatus.EXPIRED)
    }

    @Test
    fun `computeGoalStatus_shouldReturnACTIVE_whenDeadlineIsFutureAndTargetNotReached`() {
        val goal = goal(targetAmount = BigDecimal("1000.00"), targetDate = today.plusMonths(3))

        val status = goalService.computeGoalStatus(goal, BigDecimal("200.00"))

        assertThat(status).isEqualTo(GoalStatus.ACTIVE)
    }

    @Test
    fun `computeGoalStatus_shouldReturnACTIVE_whenNoDeadlineAndTargetNotReached`() {
        val goal = goal(targetAmount = BigDecimal("1000.00"), targetDate = null)

        val status = goalService.computeGoalStatus(goal, BigDecimal("500.00"))

        assertThat(status).isEqualTo(GoalStatus.ACTIVE)
    }
}
