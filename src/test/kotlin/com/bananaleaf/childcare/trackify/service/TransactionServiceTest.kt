package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.ValidationException
import com.bananaleaf.childcare.trackify.model.dto.transaction.CreateTransactionRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.CreateTransferRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.UpdateTransactionRequestDTO
import com.bananaleaf.childcare.trackify.model.entity.Account
import com.bananaleaf.childcare.trackify.model.entity.Category
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.Tag
import com.bananaleaf.childcare.trackify.model.entity.Transaction
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.model.enums.TransactionType
import com.bananaleaf.childcare.trackify.repository.AccountRepository
import com.bananaleaf.childcare.trackify.repository.BudgetRepository
import com.bananaleaf.childcare.trackify.repository.CategoryRepository
import com.bananaleaf.childcare.trackify.repository.GoalRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.TagRepository
import com.bananaleaf.childcare.trackify.repository.TransactionRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.ArgumentCaptor
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class TransactionServiceTest {

    @Mock lateinit var transactionRepository: TransactionRepository
    @Mock lateinit var accountRepository: AccountRepository
    @Mock lateinit var categoryRepository: CategoryRepository
    @Mock lateinit var tagRepository: TagRepository
    @Mock lateinit var budgetRepository: BudgetRepository
    @Mock lateinit var goalRepository: GoalRepository
    @Mock lateinit var organizationUserMappingRepository: OrganizationUserMappingRepository

    @InjectMocks lateinit var transactionService: TransactionService

    private val user = User(
        id = 1L, email = "user@example.com", passwordHash = "hash",
        displayName = "User", role = "ROLE_USER", authProvider = AuthProvider.EMAIL
    )
    private val org = Organization(
        id = 10L, name = "Test Org", type = OrganizationType.SHARED,
        createdBy = user, updatedBy = user
    )
    private val account = Account(
        id = 100L, organization = org, name = "Checking", balance = BigDecimal("1000.00"),
        currency = "USD", createdBy = user, updatedBy = user,
        createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
    )
    private val category = Category(
        id = 20L, organization = org, name = "Salary", type = CategoryType.INCOME,
        createdBy = user, updatedBy = user
    )
    private val expenseCategory = Category(
        id = 21L, organization = org, name = "Food", type = CategoryType.EXPENSE,
        createdBy = user, updatedBy = user
    )
    private val today = LocalDate.now()

    private fun stubMember() =
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(10L, 1L)).thenReturn(true)

    private fun stubSaves() {
        whenever(accountRepository.save(any<Account>())).thenAnswer { invoc -> invoc.getArgument<Account>(0) }
        whenever(transactionRepository.save(any<Transaction>())).thenAnswer { invoc -> invoc.getArgument<Transaction>(0) }
    }

    // ── createTransaction ──────────────────────────────────────────────────────

    @Test
    fun `createTransaction INCOME increments account balance`() {
        stubMember()
        stubSaves()
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 20L)).thenReturn(Optional.of(category))

        transactionService.createTransaction(
            10L,
            CreateTransactionRequestDTO(100L, TransactionType.INCOME, BigDecimal("200.00"), 20L, today, null, null, null),
            user
        )

        val captor = argumentCaptor<Account>()
        verify(accountRepository).save(captor.capture())
        assertThat(captor.firstValue.balance).isEqualByComparingTo(BigDecimal("1200.00"))
    }

    @Test
    fun `createTransaction EXPENSE decrements account balance`() {
        stubMember()
        stubSaves()
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 21L)).thenReturn(Optional.of(expenseCategory))

        transactionService.createTransaction(
            10L,
            CreateTransactionRequestDTO(100L, TransactionType.EXPENSE, BigDecimal("300.00"), 21L, today, null, null, null),
            user
        )

        val captor = argumentCaptor<Account>()
        verify(accountRepository).save(captor.capture())
        assertThat(captor.firstValue.balance).isEqualByComparingTo(BigDecimal("700.00"))
    }

    @Test
    fun `updateTransaction reverses old delta and applies new — net change is difference`() {
        stubMember()
        whenever(accountRepository.save(any<Account>())).thenAnswer { invoc -> invoc.getArgument<Account>(0) }
        whenever(transactionRepository.save(any<Transaction>())).thenAnswer { invoc -> invoc.getArgument<Transaction>(0) }
        val existingTx = Transaction(
            id = 1L, account = account, type = TransactionType.EXPENSE,
            amount = BigDecimal("100.00"), currency = "USD", category = expenseCategory,
            organization = org, transactionDate = today,
            createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )
        // Start balance at 900 (as if 100 EXPENSE was already applied)
        account.balance = BigDecimal("900.00")

        whenever(transactionRepository.findByIdAndAccountOrganizationId(1L, 10L)).thenReturn(Optional.of(existingTx))
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))

        // Change EXPENSE from 100 to 150: reverse +100 → 1000, apply -150 → 850
        transactionService.updateTransaction(
            10L, 1L,
            UpdateTransactionRequestDTO(BigDecimal("150.00"), null, null, null, null),
            user
        )

        val captor = argumentCaptor<Account>()
        verify(accountRepository).save(captor.capture())
        assertThat(captor.firstValue.balance).isEqualByComparingTo(BigDecimal("850.00"))
    }

    @Test
    fun `deleteTransaction restores account balance`() {
        stubMember()
        whenever(accountRepository.save(any<Account>())).thenAnswer { invoc -> invoc.getArgument<Account>(0) }
        val tx = Transaction(
            id = 1L, account = account, type = TransactionType.INCOME,
            amount = BigDecimal("200.00"), currency = "USD", category = category,
            organization = org, transactionDate = today,
            createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )
        account.balance = BigDecimal("1200.00")

        whenever(transactionRepository.findByIdAndAccountOrganizationId(1L, 10L)).thenReturn(Optional.of(tx))
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))

        transactionService.deleteTransaction(10L, 1L, user)

        val captor = argumentCaptor<Account>()
        verify(accountRepository).save(captor.capture())
        assertThat(captor.firstValue.balance).isEqualByComparingTo(BigDecimal("1000.00"))
    }

    @Test
    fun `updateTransaction with transferId throws ValidationException`() {
        stubMember()
        val transferTx = Transaction(
            id = 5L, account = account, type = TransactionType.TRANSFER_OUT,
            amount = BigDecimal("50.00"), currency = "USD",
            transferId = "some-uuid", organization = org, transactionDate = today,
            createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )
        whenever(transactionRepository.findByIdAndAccountOrganizationId(5L, 10L)).thenReturn(Optional.of(transferTx))

        assertThrows<ValidationException> {
            transactionService.updateTransaction(
                10L, 5L,
                UpdateTransactionRequestDTO(BigDecimal("100.00"), null, null, null, null),
                user
            )
        }
    }

    @Test
    fun `createTransaction with INCOME and null categoryId throws ValidationException`() {
        stubMember()
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))

        assertThrows<ValidationException> {
            transactionService.createTransaction(
                10L,
                CreateTransactionRequestDTO(100L, TransactionType.INCOME, BigDecimal("100.00"), null, today, null, null, null),
                user
            )
        }
    }

    @Test
    fun `createTransaction with TRANSFER_OUT and non-null categoryId throws ValidationException`() {
        stubMember()
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))

        assertThrows<ValidationException> {
            transactionService.createTransaction(
                10L,
                CreateTransactionRequestDTO(100L, TransactionType.TRANSFER_OUT, BigDecimal("100.00"), 20L, today, null, null, null),
                user
            )
        }
    }

    // ── createTransfer ─────────────────────────────────────────────────────────

    @Test
    fun `createTransfer creates two Transaction rows sharing the same transferId`() {
        stubMember()
        val toAccount = Account(
            id = 200L, organization = org, name = "Savings", balance = BigDecimal("500.00"),
            currency = "USD", createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))
        whenever(accountRepository.findByIdWithLockAndOrgId(200L, 10L)).thenReturn(Optional.of(toAccount))
        whenever(accountRepository.save(any<Account>())).thenAnswer { invoc -> invoc.getArgument<Account>(0) }
        whenever(transactionRepository.save(any<Transaction>())).thenAnswer { invoc -> invoc.getArgument<Transaction>(0) }

        val (outTx, inTx) = transactionService.createTransfer(
            10L,
            CreateTransferRequestDTO(100L, 200L, BigDecimal("150.00"), today, null),
            user
        )

        assertThat(outTx.type).isEqualTo(TransactionType.TRANSFER_OUT)
        assertThat(inTx.type).isEqualTo(TransactionType.TRANSFER_IN)
        assertThat(outTx.transferId).isNotNull().isEqualTo(inTx.transferId)
        verify(transactionRepository, times(2)).save(any())
    }

    @Test
    fun `createTransfer decrements fromAccount and increments toAccount`() {
        stubMember()
        val toAccount = Account(
            id = 200L, organization = org, name = "Savings", balance = BigDecimal("500.00"),
            currency = "USD", createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))
        whenever(accountRepository.findByIdWithLockAndOrgId(200L, 10L)).thenReturn(Optional.of(toAccount))
        whenever(accountRepository.save(any<Account>())).thenAnswer { invoc -> invoc.getArgument<Account>(0) }
        whenever(transactionRepository.save(any<Transaction>())).thenAnswer { invoc -> invoc.getArgument<Transaction>(0) }

        transactionService.createTransfer(
            10L,
            CreateTransferRequestDTO(100L, 200L, BigDecimal("150.00"), today, null),
            user
        )

        @Suppress("UNCHECKED_CAST")
        val captor = ArgumentCaptor.forClass(Account::class.java)
        verify(accountRepository, times(2)).save(captor.capture())
        val fromSaved = captor.allValues.first { it.id == 100L }
        val toSaved = captor.allValues.first { it.id == 200L }
        assertThat(fromSaved.balance).isEqualByComparingTo(BigDecimal("850.00"))
        assertThat(toSaved.balance).isEqualByComparingTo(BigDecimal("650.00"))
    }

    @Test
    fun `deleteTransaction on TRANSFER_OUT deletes both rows and reverses both balances`() {
        stubMember()
        val toAccount = Account(
            id = 200L, organization = org, name = "Savings", balance = BigDecimal("650.00"),
            currency = "USD", createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )
        account.balance = BigDecimal("850.00")
        val transferId = "abc-transfer"
        val outTx = Transaction(
            id = 10L, account = account, type = TransactionType.TRANSFER_OUT,
            amount = BigDecimal("150.00"), currency = "USD", transferId = transferId,
            organization = org, transactionDate = today,
            createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )
        val inTx = Transaction(
            id = 11L, account = toAccount, type = TransactionType.TRANSFER_IN,
            amount = BigDecimal("150.00"), currency = "USD", transferId = transferId,
            organization = org, transactionDate = today,
            createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )

        whenever(transactionRepository.findByIdAndAccountOrganizationId(10L, 10L)).thenReturn(Optional.of(outTx))
        whenever(transactionRepository.findByTransferIdAndIdNot(transferId, 10L)).thenReturn(Optional.of(inTx))
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))
        whenever(accountRepository.findByIdWithLockAndOrgId(200L, 10L)).thenReturn(Optional.of(toAccount))
        whenever(accountRepository.save(any<Account>())).thenAnswer { invoc -> invoc.getArgument<Account>(0) }

        transactionService.deleteTransaction(10L, 10L, user)

        verify(transactionRepository).delete(outTx)
        verify(transactionRepository).delete(inTx)

        @Suppress("UNCHECKED_CAST")
        val captor = ArgumentCaptor.forClass(Account::class.java)
        verify(accountRepository, times(2)).save(captor.capture())
        val fromSaved = captor.allValues.first { it.id == 100L }
        val toSaved = captor.allValues.first { it.id == 200L }
        assertThat(fromSaved.balance).isEqualByComparingTo(BigDecimal("1000.00"))
        assertThat(toSaved.balance).isEqualByComparingTo(BigDecimal("500.00"))
    }

    @Test
    fun `createTransfer with different currencies throws ValidationException`() {
        stubMember()
        val eurAccount = Account(
            id = 200L, organization = org, name = "Euro Account", balance = BigDecimal("500.00"),
            currency = "EUR", createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))
        whenever(accountRepository.findByIdWithLockAndOrgId(200L, 10L)).thenReturn(Optional.of(eurAccount))

        assertThrows<ValidationException> {
            transactionService.createTransfer(
                10L,
                CreateTransferRequestDTO(100L, 200L, BigDecimal("100.00"), today, null),
                user
            )
        }
    }

    // ── idempotency ────────────────────────────────────────────────────────────

    @Test
    fun `createTransaction with existing idempotencyKey returns existing transaction without saving`() {
        stubMember()
        val existingTx = Transaction(
            id = 99L, account = account, type = TransactionType.INCOME,
            amount = BigDecimal("100.00"), currency = "USD", category = category,
            organization = org, idempotencyKey = "key-123",
            transactionDate = today, createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )
        whenever(transactionRepository.findByOrganizationIdAndIdempotencyKey(10L, "key-123"))
            .thenReturn(Optional.of(existingTx))

        val result = transactionService.createTransaction(
            10L,
            CreateTransactionRequestDTO(100L, TransactionType.INCOME, BigDecimal("100.00"), 20L, today, null, null, "key-123"),
            user
        )

        assertThat(result.id).isEqualTo(99L)
        verify(transactionRepository, never()).save(any())
        verify(accountRepository, never()).save(any())
    }

    @Test
    fun `createTransaction with same idempotencyKey in different org creates new transaction`() {
        val otherOrg = Organization(id = 99L, name = "Other", type = OrganizationType.SHARED, createdBy = user, updatedBy = user)
        val otherAccount = Account(
            id = 300L, organization = otherOrg, name = "Other Account", balance = BigDecimal("500.00"),
            currency = "USD", createdBy = user, updatedBy = user,
            createdAt = LocalDateTime.now(), updatedAt = LocalDateTime.now()
        )
        val otherCategory = Category(
            id = 30L, organization = otherOrg, name = "Other",
            type = CategoryType.INCOME, createdBy = user, updatedBy = user
        )
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(99L, 1L)).thenReturn(true)
        whenever(transactionRepository.findByOrganizationIdAndIdempotencyKey(99L, "key-xyz")).thenReturn(Optional.empty())
        whenever(accountRepository.findByIdWithLockAndOrgId(300L, 99L)).thenReturn(Optional.of(otherAccount))
        whenever(categoryRepository.findByOrganizationIdAndId(99L, 30L)).thenReturn(Optional.of(otherCategory))
        whenever(accountRepository.save(any<Account>())).thenAnswer { invoc -> invoc.getArgument<Account>(0) }
        whenever(transactionRepository.save(any<Transaction>())).thenAnswer { invoc -> invoc.getArgument<Transaction>(0) }

        transactionService.createTransaction(
            99L,
            CreateTransactionRequestDTO(300L, TransactionType.INCOME, BigDecimal("100.00"), 30L, today, null, null, "key-xyz"),
            user
        )

        verify(transactionRepository).save(any())
    }

    @Test
    fun `createTransaction with null idempotencyKey skips idempotency check`() {
        stubMember()
        stubSaves()
        whenever(accountRepository.findByIdWithLockAndOrgId(100L, 10L)).thenReturn(Optional.of(account))
        whenever(categoryRepository.findByOrganizationIdAndId(10L, 20L)).thenReturn(Optional.of(category))

        transactionService.createTransaction(
            10L,
            CreateTransactionRequestDTO(100L, TransactionType.INCOME, BigDecimal("100.00"), 20L, today, null, null, null),
            user
        )

        verify(transactionRepository, never()).findByOrganizationIdAndIdempotencyKey(any(), any())
    }
}
