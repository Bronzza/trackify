package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.budget.BudgetCategoryRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.budget.BudgetResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.budget.CreateBudgetRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.budget.UpdateBudgetRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.budget.toResponseDTO
import com.bananaleaf.childcare.trackify.service.BudgetService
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
import java.time.LocalDate

@RestController
@RequestMapping("/api/budgets")
class BudgetController(
    private val budgetService: BudgetService,
    private val organizationContextHolder: OrganizationContextHolder
) {

    @PostMapping
    fun createBudget(
        @Valid @RequestBody request: CreateBudgetRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<BudgetResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        val budget = budgetService.createBudget(
            org.id!!, request.name, request.budgetAmount, request.periodType,
            request.startDate, request.endDate, request.categoryIds, user
        )
        return ResponseEntity.status(HttpStatus.CREATED)
            .body(budgetService.toResponse(budget))
    }

    @GetMapping
    fun listBudgets(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<List<BudgetResponseDTO>> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(budgetService.listBudgets(org.id!!, user).map { budgetService.toResponse(it) })
    }

    @GetMapping("/{id}")
    fun getBudget(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<BudgetResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(budgetService.toResponse(budgetService.getBudget(org.id!!, id, user)))
    }

    @PutMapping("/{id}")
    fun updateBudget(
        @PathVariable id: Long,
        @RequestBody request: UpdateBudgetRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<BudgetResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        val budget = budgetService.updateBudget(
            org.id!!, id, request.name, request.budgetAmount, request.periodType,
            request.startDate, request.endDate, user
        )
        return ResponseEntity.ok(budgetService.toResponse(budget))
    }

    @DeleteMapping("/{id}")
    fun deleteBudget(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        budgetService.deleteBudget(org.id!!, id, user)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/{id}/categories")
    fun addCategory(
        @PathVariable id: Long,
        @Valid @RequestBody request: BudgetCategoryRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        budgetService.addCategoryToBudget(org.id!!, id, request.categoryId, user)
        return ResponseEntity.noContent().build()
    }

    @DeleteMapping("/{id}/categories/{categoryId}")
    fun removeCategory(
        @PathVariable id: Long,
        @PathVariable categoryId: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        budgetService.removeCategoryFromBudget(org.id!!, id, categoryId, user)
        return ResponseEntity.noContent().build()
    }
}
