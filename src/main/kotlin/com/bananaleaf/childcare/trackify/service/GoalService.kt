package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.model.entity.Goal
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.GoalStatus
import com.bananaleaf.childcare.trackify.model.enums.TransactionType
import com.bananaleaf.childcare.trackify.model.dto.goal.CreateGoalRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.goal.UpdateGoalRequestDTO
import com.bananaleaf.childcare.trackify.repository.GoalRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.TransactionRepository
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

@Service
class GoalService(
    private val goalRepository: GoalRepository,
    private val transactionRepository: TransactionRepository,
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository,
    private val organizationSecurityService: OrganizationSecurityService
) {

    fun createGoal(
        orgId: Long,
        request: CreateGoalRequestDTO,
        currentUser: User
    ): Goal {
        requireMembership(orgId, currentUser)

        val name = request.name
        val targetAmount = request.targetAmount
        val targetDate = request.targetDate

        validateGoalNameUnique(orgId, name)

        val org = organizationRepository.findById(orgId)
            .orElseThrow { NotFoundException(ErrorMessages.ORGANIZATION_NOT_FOUND) }
        val now = LocalDateTime.now()
        return goalRepository.save(
            Goal(
                organization = org,
                name = name,
                targetAmount = targetAmount,
                targetDate = targetDate,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    fun listGoals(orgId: Long, currentUser: User): List<Goal> {
        requireMembership(orgId, currentUser)
        return goalRepository.findByOrganizationId(orgId)
    }

    fun getGoal(orgId: Long, id: Long, currentUser: User): Goal {
        requireMembership(orgId, currentUser)
        return goalRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Goal not found") }
    }

    fun updateGoal(
        orgId: Long,
        id: Long,
        request: UpdateGoalRequestDTO,
        currentUser: User
    ): Goal {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)

        val name = request.name
        val targetAmount = request.targetAmount
        val targetDate = request.targetDate

        val goal = goalRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Goal not found") }

        validateGoalNameChangeConflict(orgId, name, goal.name)

        name?.let { goal.name = it }
        targetAmount?.let { goal.targetAmount = it }
        targetDate?.let { goal.targetDate = it }
        goal.updatedAt = LocalDateTime.now()
        return goalRepository.save(goal)
    }

    fun deleteGoal(orgId: Long, id: Long, currentUser: User) {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        val goal = goalRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Goal not found") }
        goalRepository.delete(goal)
    }

    fun computeCurrentSavedAmount(goalId: Long): BigDecimal {
        val incomeTypes = listOf(TransactionType.INCOME, TransactionType.TRANSFER_IN)
        return transactionRepository.sumAmountByGoalIdAndTypes(goalId, incomeTypes) ?: BigDecimal.ZERO
    }

    fun computeGoalStatus(goal: Goal, savedAmount: BigDecimal): GoalStatus {
        if (savedAmount >= goal.targetAmount) return GoalStatus.ACHIEVED
        if (goal.targetDate != null && goal.targetDate!! < LocalDate.now()) return GoalStatus.EXPIRED
        return GoalStatus.ACTIVE
    }

    fun findByOrgAndId(orgId: Long, goalId: Long): Goal {
        return goalRepository.findByOrganizationIdAndId(orgId, goalId)
            .orElseThrow { NotFoundException("Goal not found in organization") }
    }

    private fun validateGoalNameUnique(orgId: Long, name: String) {
        if (goalRepository.existsByOrganizationIdAndName(orgId, name)) {
            throw ConflictException("Goal with this name already exists")
        }
    }

    private fun validateGoalNameChangeConflict(orgId: Long, newName: String?, currentName: String) {
        if (newName != null && newName != currentName && goalRepository.existsByOrganizationIdAndName(orgId, newName)) {
            throw ConflictException("Goal with this name already exists")
        }
    }

    private fun requireMembership(orgId: Long, currentUser: User) {
        if (!organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException(ErrorMessages.ACCESS_DENIED_TO_ORGANIZATION)
        }
    }
}
