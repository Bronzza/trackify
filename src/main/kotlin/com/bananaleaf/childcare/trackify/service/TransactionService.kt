package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.entity.Account
import com.bananaleaf.childcare.trackify.model.entity.Budget
import com.bananaleaf.childcare.trackify.model.entity.Category
import com.bananaleaf.childcare.trackify.model.entity.Goal
import com.bananaleaf.childcare.trackify.model.entity.Tag
import com.bananaleaf.childcare.trackify.model.entity.Transaction
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.TransactionType
import com.bananaleaf.childcare.trackify.model.dto.transaction.CreateTransactionRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.CreateTransferRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.UpdateTransactionRequestDTO
import com.bananaleaf.childcare.trackify.repository.AccountRepository
import com.bananaleaf.childcare.trackify.repository.BudgetRepository
import com.bananaleaf.childcare.trackify.repository.CategoryRepository
import com.bananaleaf.childcare.trackify.repository.GoalRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.TagRepository
import com.bananaleaf.childcare.trackify.repository.TransactionRepository
import jakarta.persistence.criteria.JoinType
import org.springframework.data.domain.Page
import org.springframework.data.domain.Pageable
import org.springframework.data.jpa.domain.Specification
import org.springframework.stereotype.Service
import org.springframework.transaction.annotation.Transactional
import java.math.BigDecimal
import java.math.RoundingMode
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.UUID

data class TransactionFilters(
    val accountId: Long? = null,
    val categoryId: Long? = null,
    val tagId: Long? = null,
    val type: TransactionType? = null,
    val startDate: LocalDate? = null,
    val endDate: LocalDate? = null
)

@Service
class TransactionService(
    private val transactionRepository: TransactionRepository,
    private val accountRepository: AccountRepository,
    private val categoryRepository: CategoryRepository,
    private val tagRepository: TagRepository,
    private val budgetRepository: BudgetRepository,
    private val goalRepository: GoalRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository
) {

    companion object {
        private const val ACCOUNT_NOT_FOUND = "Account not found"
        private const val TRANSACTION_NOT_FOUND = "Transaction not found"
    }

    @Transactional
    fun createTransaction(
        orgId: Long,
        request: CreateTransactionRequestDTO,
        currentUser: User
    ): Transaction {
        requireMembership(orgId, currentUser)

        val accountId = request.accountId
        val type = request.type
        val amount = request.amount
        val categoryId = request.categoryId
        val transactionDate = request.transactionDate
        val description = request.description
        val tagIds = request.tagIds
        val idempotencyKey = request.idempotencyKey
        val budgetId = request.budgetId
        val goalId = request.goalId

        if (idempotencyKey != null) {
            val existing = transactionRepository.findByOrganizationIdAndIdempotencyKey(orgId, idempotencyKey)
            if (existing.isPresent) return existing.get()
        }

        val normalizedAmount = normalizeAmount(amount)

        // Acquire the lock first — avoids L1 cache stale reads from a prior non-locked load
        val lockedAccount = accountRepository.findByIdWithLockAndOrgId(accountId, orgId)
            .orElseThrow { NotFoundException(ACCOUNT_NOT_FOUND) }

        val category = enforceCategory(orgId, type, categoryId)
        val tags = resolveTags(orgId, tagIds)
        val budget = resolveBudget(orgId, budgetId, type)
        val goal = resolveGoal(orgId, goalId, type)

        applyBalanceDelta(lockedAccount, type, normalizedAmount)
        accountRepository.save(lockedAccount)

        val now = LocalDateTime.now()
        val transaction = Transaction(
            account = lockedAccount,
            type = type,
            amount = normalizedAmount,
            currency = lockedAccount.currency,
            category = category,
            organization = lockedAccount.organization,
            idempotencyKey = idempotencyKey,
            transactionDate = transactionDate,
            description = description,
            budget = budget,
            goal = goal,
            createdBy = currentUser,
            updatedBy = currentUser,
            createdAt = now,
            updatedAt = now
        )
        transaction.tags = tags.toMutableSet()
        return transactionRepository.save(transaction)
    }

    @Transactional
    fun createTransfer(
        orgId: Long,
        request: CreateTransferRequestDTO,
        currentUser: User
    ): Pair<Transaction, Transaction> {
        requireMembership(orgId, currentUser)

        val fromAccountId = request.fromAccountId
        val toAccountId = request.toAccountId
        val amount = request.amount
        val transactionDate = request.transactionDate
        val description = request.description

        validateDifferentAccounts(fromAccountId, toAccountId)

        val normalizedAmount = normalizeAmount(amount)
        val transferId = UUID.randomUUID().toString()

        // Acquire locks first — prevents L1 cache stale reads and serializes concurrent balance mutations
        val lockedFrom = accountRepository.findByIdWithLockAndOrgId(fromAccountId, orgId)
            .orElseThrow { NotFoundException("Source account not found") }
        val lockedTo = accountRepository.findByIdWithLockAndOrgId(toAccountId, orgId)
            .orElseThrow { NotFoundException("Destination account not found") }

        validateSameCurrency(lockedFrom, lockedTo)

        lockedFrom.balance = lockedFrom.balance.subtract(normalizedAmount)
        lockedTo.balance = lockedTo.balance.add(normalizedAmount)
        accountRepository.save(lockedFrom)
        accountRepository.save(lockedTo)

        val now = LocalDateTime.now()
        val org = lockedFrom.organization

        val outTx = transactionRepository.save(Transaction(
            account = lockedFrom,
            type = TransactionType.TRANSFER_OUT,
            amount = normalizedAmount,
            currency = lockedFrom.currency,
            transferId = transferId,
            organization = org,
            transactionDate = transactionDate,
            description = description,
            createdBy = currentUser,
            updatedBy = currentUser,
            createdAt = now,
            updatedAt = now
        ))

        val inTx = transactionRepository.save(Transaction(
            account = lockedTo,
            type = TransactionType.TRANSFER_IN,
            amount = normalizedAmount,
            currency = lockedTo.currency,
            transferId = transferId,
            organization = org,
            transactionDate = transactionDate,
            description = description,
            createdBy = currentUser,
            updatedBy = currentUser,
            createdAt = now,
            updatedAt = now
        ))

        return Pair(outTx, inTx)
    }

    fun listTransactions(
        orgId: Long,
        filters: TransactionFilters,
        pageable: Pageable,
        currentUser: User
    ): Page<Transaction> {
        requireMembership(orgId, currentUser)
        return transactionRepository.findAll(buildSpecification(orgId, filters), pageable)
    }

    fun getTransactionById(orgId: Long, id: Long, currentUser: User): Transaction {
        requireMembership(orgId, currentUser)
        return transactionRepository.findByIdAndAccountOrganizationId(id, orgId)
            .orElseThrow { NotFoundException(TRANSACTION_NOT_FOUND) }
    }

    @Transactional
    fun updateTransaction(
        orgId: Long,
        id: Long,
        request: UpdateTransactionRequestDTO,
        currentUser: User
    ): Transaction {
        requireMembership(orgId, currentUser)

        val newAmount = request.amount
        val newCategoryId = request.categoryId
        val newTransactionDate = request.transactionDate
        val newDescription = request.description
        val newTagIds = request.tagIds
        val newBudgetId = request.budgetId
        val newGoalId = request.goalId

        val transaction = transactionRepository.findByIdAndAccountOrganizationId(id, orgId)
            .orElseThrow { NotFoundException(TRANSACTION_NOT_FOUND) }

        validateNotTransfer(transaction)

        val oldAmount = transaction.amount
        val effectiveAmount = if (newAmount != null) normalizeAmount(newAmount) else oldAmount

        if (newCategoryId != null) {
            transaction.category = enforceCategory(orgId, transaction.type, newCategoryId)
        }

        val lockedAccount = accountRepository.findByIdWithLockAndOrgId(transaction.account.id!!, orgId)
            .orElseThrow { NotFoundException(ACCOUNT_NOT_FOUND) }

        reverseBalanceDelta(lockedAccount, transaction.type, oldAmount)
        applyBalanceDelta(lockedAccount, transaction.type, effectiveAmount)
        accountRepository.save(lockedAccount)

        transaction.amount = effectiveAmount
        if (newTransactionDate != null) transaction.transactionDate = newTransactionDate
        if (newDescription != null) transaction.description = newDescription
        if (newTagIds != null) transaction.tags = resolveTags(orgId, newTagIds).toMutableSet()
        if (newBudgetId != null) transaction.budget = resolveBudget(orgId, newBudgetId, transaction.type)
        if (newGoalId != null) transaction.goal = resolveGoal(orgId, newGoalId, transaction.type)
        transaction.updatedBy = currentUser
        transaction.updatedAt = LocalDateTime.now()

        return transactionRepository.save(transaction)
    }

    @Transactional
    fun deleteTransaction(orgId: Long, id: Long, currentUser: User) {
        requireMembership(orgId, currentUser)

        val transaction = transactionRepository.findByIdAndAccountOrganizationId(id, orgId)
            .orElseThrow { NotFoundException(TRANSACTION_NOT_FOUND) }

        if (transaction.transferId != null) {
            val paired = transactionRepository.findByTransferIdAndIdNot(transaction.transferId!!, id)
                .orElseThrow { NotFoundException("Paired transfer transaction not found — data may be corrupted") }

            val lockedAccount1 = accountRepository.findByIdWithLockAndOrgId(transaction.account.id!!, orgId)
                .orElseThrow { NotFoundException(ACCOUNT_NOT_FOUND) }
            val lockedAccount2 = accountRepository.findByIdWithLockAndOrgId(paired.account.id!!, orgId)
                .orElseThrow { NotFoundException(ACCOUNT_NOT_FOUND) }

            reverseBalanceDelta(lockedAccount1, transaction.type, transaction.amount)
            reverseBalanceDelta(lockedAccount2, paired.type, paired.amount)
            accountRepository.save(lockedAccount1)
            accountRepository.save(lockedAccount2)

            transactionRepository.delete(transaction)
            transactionRepository.delete(paired)
        } else {
            val lockedAccount = accountRepository.findByIdWithLockAndOrgId(transaction.account.id!!, orgId)
                .orElseThrow { NotFoundException(ACCOUNT_NOT_FOUND) }
            reverseBalanceDelta(lockedAccount, transaction.type, transaction.amount)
            accountRepository.save(lockedAccount)
            transactionRepository.delete(transaction)
        }
    }

    private fun validateDifferentAccounts(fromAccountId: Long, toAccountId: Long) {
        if (fromAccountId == toAccountId) {
            throw ValidationException("Source and destination accounts must be different")
        }
    }

    private fun validateSameCurrency(from: Account, to: Account) {
        if (from.currency != to.currency) {
            throw ValidationException("Cross-currency transfers not supported")
        }
    }

    private fun validateNotTransfer(transaction: Transaction) {
        if (transaction.transferId != null) {
            throw ValidationException("Transfers cannot be updated — delete and recreate instead")
        }
    }

    private fun normalizeAmount(amount: BigDecimal): BigDecimal {
        if (amount <= BigDecimal.ZERO) throw ValidationException("Amount must be positive")
        return amount.setScale(2, RoundingMode.HALF_UP)
    }

    private fun enforceCategory(orgId: Long, type: TransactionType, categoryId: Long?): Category? {
        return when (type) {
            TransactionType.INCOME, TransactionType.EXPENSE -> {
                if (categoryId == null) throw ValidationException("Category is required for $type transactions")
                categoryRepository.findByOrganizationIdAndId(orgId, categoryId)
                    .orElseThrow { NotFoundException("Category not found in organization") }
            }
            TransactionType.TRANSFER_OUT, TransactionType.TRANSFER_IN -> {
                if (categoryId != null) throw ValidationException("Transfer transactions must not have a category")
                null
            }
        }
    }

    private fun resolveBudget(orgId: Long, budgetId: Long?, type: TransactionType): Budget? {
        if (budgetId == null) return null
        if (type != TransactionType.EXPENSE) {
            throw ValidationException("Only EXPENSE transactions can be linked to a budget")
        }
        val budget = budgetRepository.findByOrganizationIdAndId(orgId, budgetId)
            .orElseThrow { NotFoundException("Budget not found in organization") }
        if (budget.endDate != null && budget.endDate!! < LocalDate.now()) {
            throw ValidationException("Cannot link transaction to an expired budget")
        }
        return budget
    }

    private fun resolveGoal(orgId: Long, goalId: Long?, type: TransactionType): Goal? {
        if (goalId == null) return null
        if (type != TransactionType.INCOME && type != TransactionType.TRANSFER_IN) {
            throw ValidationException("Only INCOME or TRANSFER_IN transactions can be linked to a goal")
        }
        val goal = goalRepository.findByOrganizationIdAndId(orgId, goalId)
            .orElseThrow { NotFoundException("Goal not found in organization") }
        if (goal.targetDate != null && goal.targetDate!! < LocalDate.now()) {
            throw ValidationException("Cannot link transaction to an expired goal")
        }
        return goal
    }

    private fun resolveTags(orgId: Long, tagIds: List<Long>?): List<Tag> {
        if (tagIds.isNullOrEmpty()) return emptyList()
        return tagIds.map { tagId ->
            tagRepository.findByOrganizationIdAndId(orgId, tagId)
                .orElseThrow { NotFoundException("Tag $tagId not found in organization") }
        }
    }

    private fun applyBalanceDelta(account: Account, type: TransactionType, amount: BigDecimal) {
        account.balance = when (type) {
            TransactionType.INCOME, TransactionType.TRANSFER_IN -> account.balance.add(amount)
            TransactionType.EXPENSE, TransactionType.TRANSFER_OUT -> account.balance.subtract(amount)
        }
    }

    private fun reverseBalanceDelta(account: Account, type: TransactionType, amount: BigDecimal) {
        account.balance = when (type) {
            TransactionType.INCOME, TransactionType.TRANSFER_IN -> account.balance.subtract(amount)
            TransactionType.EXPENSE, TransactionType.TRANSFER_OUT -> account.balance.add(amount)
        }
    }

    private fun buildSpecification(orgId: Long, filters: TransactionFilters): Specification<Transaction> {
        return Specification { root, query, cb ->
            val predicates = mutableListOf(
                cb.equal(root.get<Any>("organization").get<Long>("id"), orgId)
            )
            filters.accountId?.let {
                predicates.add(cb.equal(root.get<Any>("account").get<Long>("id"), it))
            }
            filters.categoryId?.let {
                predicates.add(cb.equal(root.get<Any>("category").get<Long>("id"), it))
            }
            filters.tagId?.let { tagId ->
                val join = root.join<Transaction, Tag>("tags", JoinType.INNER)
                predicates.add(cb.equal(join.get<Long>("id"), tagId))
                query?.distinct(true)
            }
            filters.type?.let {
                predicates.add(cb.equal(root.get<TransactionType>("type"), it))
            }
            filters.startDate?.let {
                predicates.add(cb.greaterThanOrEqualTo(root.get("transactionDate"), it))
            }
            filters.endDate?.let {
                predicates.add(cb.lessThanOrEqualTo(root.get("transactionDate"), it))
            }
            cb.and(*predicates.toTypedArray())
        }
    }

    private fun requireMembership(orgId: Long, currentUser: User) {
        if (!organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException(ErrorMessages.ACCESS_DENIED_TO_ORGANIZATION)
        }
    }
}
