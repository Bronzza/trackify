package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Goal
import com.bananaleaf.childcare.trackify.model.entity.GoalTransactionMapping
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.GoalStatus
import com.bananaleaf.childcare.trackify.model.enums.TransactionType
import com.bananaleaf.childcare.trackify.repository.GoalRepository
import com.bananaleaf.childcare.trackify.repository.GoalTransactionMappingRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.TransactionRepository
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

@Service
class GoalService(
    private val goalRepository: GoalRepository,
    private val goalTransactionMappingRepository: GoalTransactionMappingRepository,
    private val transactionRepository: TransactionRepository,
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository,
    private val organizationSecurityService: OrganizationSecurityService
) {

    fun createGoal(
        orgId: Long,
        name: String,
        targetAmount: BigDecimal,
        targetDate: LocalDate?,
        currentUser: User
    ): Goal {
        requireMembership(orgId, currentUser)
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
        name: String?,
        targetAmount: BigDecimal?,
        targetDate: LocalDate?,
        currentUser: User
    ): Goal {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        val goal = goalRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException("Goal not found") }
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

    fun linkTransactionToGoal(orgId: Long, goalId: Long, transactionId: Long, currentUser: User) {
        requireMembership(orgId, currentUser)
        val goal = goalRepository.findByOrganizationIdAndId(orgId, goalId)
            .orElseThrow { NotFoundException("Goal not found") }
        val transaction = transactionRepository.findByIdAndAccountOrganizationId(transactionId, orgId)
            .orElseThrow { NotFoundException("Transaction not found in organization") }
        if (transaction.type != TransactionType.INCOME && transaction.type != TransactionType.TRANSFER_IN) {
            throw ValidationException("Only INCOME or TRANSFER_IN transactions can be linked to goals")
        }
        if (goalTransactionMappingRepository.findByGoalIdAndTransactionId(goalId, transactionId).isPresent) {
            throw ConflictException("Transaction is already linked to this goal")
        }
        goalTransactionMappingRepository.save(GoalTransactionMapping(goal = goal, transaction = transaction))
    }

    fun unlinkTransactionFromGoal(orgId: Long, goalId: Long, transactionId: Long, currentUser: User) {
        requireMembership(orgId, currentUser)
        goalRepository.findByOrganizationIdAndId(orgId, goalId)
            .orElseThrow { NotFoundException("Goal not found") }
        if (goalTransactionMappingRepository.findByGoalIdAndTransactionId(goalId, transactionId).isEmpty) {
            throw NotFoundException("Transaction is not linked to this goal")
        }
        goalTransactionMappingRepository.deleteByGoalIdAndTransactionId(goalId, transactionId)
    }

    @Transactional(readOnly = true)
    fun computeCurrentSavedAmount(goalId: Long): BigDecimal {
        return goalTransactionMappingRepository.findByGoalId(goalId)
            .fold(BigDecimal.ZERO) { acc, mapping -> acc + mapping.transaction.amount }
    }

    fun computeGoalStatus(goal: Goal, savedAmount: BigDecimal): GoalStatus {
        if (savedAmount >= goal.targetAmount) return GoalStatus.ACHIEVED
        if (goal.targetDate != null && goal.targetDate!! < LocalDate.now()) return GoalStatus.EXPIRED
        return GoalStatus.ACTIVE
    }

    private fun requireMembership(orgId: Long, currentUser: User) {
        if (!organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException(ErrorMessages.ACCESS_DENIED_TO_ORGANIZATION)
        }
    }
}
