package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.account.AccountResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.account.CreateAccountRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.account.UpdateAccountRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.account.toResponseDTO
import com.bananaleaf.childcare.trackify.service.AccountService
import com.bananaleaf.childcare.trackify.service.OrganizationContextHolder
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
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
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/accounts")
class AccountController(
    private val accountService: AccountService,
    private val organizationContextHolder: OrganizationContextHolder
) {

    @PostMapping
    fun createAccount(
        @Valid @RequestBody request: CreateAccountRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<AccountResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(accountService.createAccount(org.id!!, request.name, request.initialBalance, request.currency, user).toResponseDTO())
    }

    @GetMapping
    fun listAccounts(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<List<AccountResponseDTO>> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(accountService.listAccounts(org.id!!, user).map { it.toResponseDTO() })
    }

    @GetMapping("/{id}")
    fun getAccountById(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<AccountResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(accountService.getAccountById(org.id!!, id, user).toResponseDTO())
    }

    @PutMapping("/{id}")
    fun updateAccount(
        @PathVariable id: Long,
        @Valid @RequestBody request: UpdateAccountRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<AccountResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(accountService.updateAccount(org.id!!, id, request.name, user).toResponseDTO())
    }

    @DeleteMapping("/{id}")
    fun deleteAccount(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        accountService.deleteAccount(org.id!!, id, user)
        return ResponseEntity.noContent().build()
    }
}
