package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.model.entity.Account
import com.bananaleaf.childcare.trackify.model.entity.OrganizationRole
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.repository.AccountRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.TransactionRepository
import org.springframework.stereotype.Service
import java.math.BigDecimal
import java.time.LocalDateTime

@Service
class AccountService(
    private val accountRepository: AccountRepository,
    private val transactionRepository: TransactionRepository,
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository,
    private val organizationSecurityService: OrganizationSecurityService
) {

    companion object {
        private const val ACCOUNT_NOT_FOUND = "Account not found"
    }

    fun createAccount(
        orgId: Long,
        name: String,
        initialBalance: BigDecimal?,
        currency: String?,
        currentUser: User
    ): Account {
        requireMembership(orgId, currentUser)
        val org = organizationRepository.findById(orgId)
            .orElseThrow { NotFoundException(ErrorMessages.ORGANIZATION_NOT_FOUND) }
        val now = LocalDateTime.now()
        return accountRepository.save(
            Account(
                organization = org,
                name = name,
                balance = initialBalance ?: BigDecimal.ZERO,
                currency = if (currency.isNullOrBlank()) "USD" else currency,
                createdBy = currentUser,
                updatedBy = currentUser,
                createdAt = now,
                updatedAt = now
            )
        )
    }

    fun listAccounts(orgId: Long, currentUser: User): List<Account> {
        requireMembership(orgId, currentUser)
        return accountRepository.findByOrganizationId(orgId)
    }

    fun getAccountById(orgId: Long, id: Long, currentUser: User): Account {
        requireMembership(orgId, currentUser)
        return accountRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException(ACCOUNT_NOT_FOUND) }
    }

    fun updateAccount(orgId: Long, id: Long, name: String, currentUser: User): Account {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        val account = accountRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException(ACCOUNT_NOT_FOUND) }
        account.name = name
        account.updatedBy = currentUser
        account.updatedAt = LocalDateTime.now()
        return accountRepository.save(account)
    }

    fun deleteAccount(orgId: Long, id: Long, currentUser: User) {
        organizationSecurityService.requireRole(orgId, currentUser.id!!, OrganizationRole.ADMIN)
        val account = accountRepository.findByOrganizationIdAndId(orgId, id)
            .orElseThrow { NotFoundException(ACCOUNT_NOT_FOUND) }
        if (transactionRepository.existsByAccountId(id)) {
            throw ConflictException("Account has associated transactions")
        }
        accountRepository.delete(account)
    }

    private fun requireMembership(orgId: Long, currentUser: User) {
        if (!organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException(ErrorMessages.ACCESS_DENIED_TO_ORGANIZATION)
        }
    }
}
