package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.transaction.CreateTransactionRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.CreateTransferRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.PagedTransactionResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.TransactionResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.TransferResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.UpdateTransactionRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.toPagedResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.toResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.transaction.toTransferResponseDTO
import com.bananaleaf.childcare.trackify.model.enums.TransactionType
import com.bananaleaf.childcare.trackify.service.OrganizationContextHolder
import com.bananaleaf.childcare.trackify.service.TransactionFilters
import com.bananaleaf.childcare.trackify.service.TransactionService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.data.domain.Sort
import org.springframework.data.web.PageableDefault
import org.springframework.data.domain.Pageable
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.PutMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController
import java.time.LocalDate

@RestController
@RequestMapping("/api/transactions")
class TransactionController(
    private val transactionService: TransactionService,
    private val organizationContextHolder: OrganizationContextHolder
) {

    @PostMapping
    fun createTransaction(
        @Valid @RequestBody request: CreateTransactionRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<TransactionResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.status(HttpStatus.CREATED).body(
            transactionService.createTransaction(
                org.id!!, request.accountId, request.type, request.amount,
                request.categoryId, request.transactionDate, request.description,
                request.tagIds, request.idempotencyKey, request.budgetId, request.goalId, user
            ).toResponseDTO()
        )
    }

    @PostMapping("/transfer")
    fun createTransfer(
        @Valid @RequestBody request: CreateTransferRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<TransferResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.status(HttpStatus.CREATED).body(
            transactionService.createTransfer(
                org.id!!, request.fromAccountId, request.toAccountId, request.amount,
                request.transactionDate, request.description, user
            ).toTransferResponseDTO()
        )
    }

    @GetMapping
    fun listTransactions(
        @RequestParam(required = false) startDate: LocalDate?,
        @RequestParam(required = false) endDate: LocalDate?,
        @RequestParam(required = false) categoryId: Long?,
        @RequestParam(required = false) tagId: Long?,
        @RequestParam(required = false) type: TransactionType?,
        @RequestParam(required = false) accountId: Long?,
        @PageableDefault(size = 20, sort = ["transactionDate"], direction = Sort.Direction.DESC) pageable: Pageable,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<PagedTransactionResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(
            transactionService.listTransactions(
                org.id!!, TransactionFilters(accountId, categoryId, tagId, type, startDate, endDate), pageable, user
            ).toPagedResponseDTO()
        )
    }

    @GetMapping("/{id}")
    fun getTransactionById(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<TransactionResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(transactionService.getTransactionById(org.id!!, id, user).toResponseDTO())
    }

    @PutMapping("/{id}")
    fun updateTransaction(
        @PathVariable id: Long,
        @RequestBody request: UpdateTransactionRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<TransactionResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(
            transactionService.updateTransaction(
                org.id!!, id, request.amount, request.categoryId,
                request.transactionDate, request.description, request.tagIds,
                request.budgetId, request.goalId, user
            ).toResponseDTO()
        )
    }

    @DeleteMapping("/{id}")
    fun deleteTransaction(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        transactionService.deleteTransaction(org.id!!, id, user)
        return ResponseEntity.noContent().build()
    }
}
