package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.AbstractIntegrationTest
import com.bananaleaf.childcare.trackify.model.dto.transaction.CreateTransactionRequestDTO
import com.bananaleaf.childcare.trackify.model.entity.Account
import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import com.bananaleaf.childcare.trackify.model.enums.TransactionType
import com.bananaleaf.childcare.trackify.repository.AccountRepository
import com.bananaleaf.childcare.trackify.repository.CategoryRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.UserRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.springframework.beans.factory.annotation.Autowired
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime
import java.util.Collections
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class TransactionServiceConcurrencyTest : AbstractIntegrationTest() {

    @Autowired private lateinit var transactionService: TransactionService
    @Autowired private lateinit var accountRepository: AccountRepository
    @Autowired private lateinit var categoryRepository: CategoryRepository
    @Autowired private lateinit var userRepository: UserRepository
    @Autowired private lateinit var organizationRepository: OrganizationRepository

    @Test
    fun `concurrent expense transactions do not lose balance updates due to pessimistic lock`() {
        val (_, orgId) = registerAndGetPersonalOrgId()
        val user = userRepository.findByEmail("user@example.com").get()
        val org = organizationRepository.findById(orgId).get()

        val expenseCategory = categoryRepository.findByOrganizationId(orgId)
            .first { it.type == CategoryType.EXPENSE }

        val account = accountRepository.save(Account(
            organization = org,
            name = "Concurrency Test Account",
            balance = BigDecimal("1000.00"),
            currency = "USD",
            createdBy = user,
            updatedBy = user,
            createdAt = LocalDateTime.now(),
            updatedAt = LocalDateTime.now()
        ))

        val startLatch = CountDownLatch(1)
        val doneLatch = CountDownLatch(10)
        val errors = Collections.synchronizedList(mutableListOf<Throwable>())

        repeat(10) {
            Thread {
                try {
                    startLatch.await()
                    transactionService.createTransaction(
                        orgId,
                        CreateTransactionRequestDTO(account.id!!, TransactionType.EXPENSE, BigDecimal("100.00"), expenseCategory.id!!, LocalDate.now(), "Concurrency test", null, null),
                        user
                    )
                } catch (e: Throwable) {
                    errors.add(e)
                } finally {
                    doneLatch.countDown()
                }
            }.start()
        }

        startLatch.countDown()
        val completed = doneLatch.await(30, TimeUnit.SECONDS)

        assertThat(completed).isTrue()
        assertThat(errors).isEmpty()

        val finalAccount = accountRepository.findById(account.id!!).get()
        assertThat(finalAccount.balance).isEqualByComparingTo(BigDecimal("0.00"))
    }
}
