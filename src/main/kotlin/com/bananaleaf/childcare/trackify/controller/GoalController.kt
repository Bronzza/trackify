package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.goal.CreateGoalRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.goal.GoalResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.goal.GoalTransactionRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.goal.UpdateGoalRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.goal.toResponseDTO
import com.bananaleaf.childcare.trackify.service.GoalService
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
@RequestMapping("/api/goals")
class GoalController(
    private val goalService: GoalService,
    private val organizationContextHolder: OrganizationContextHolder
) {

    @PostMapping
    fun createGoal(
        @Valid @RequestBody request: CreateGoalRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<GoalResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        val goal = goalService.createGoal(org.id!!, request.name, request.targetAmount, request.targetDate, user)
        val savedAmount = goalService.computeCurrentSavedAmount(goal.id!!)
        val status = goalService.computeGoalStatus(goal, savedAmount)
        return ResponseEntity.status(HttpStatus.CREATED).body(goal.toResponseDTO(savedAmount, status))
    }

    @GetMapping
    fun listGoals(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<List<GoalResponseDTO>> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        val response = goalService.listGoals(org.id!!, user).map { goal ->
            val savedAmount = goalService.computeCurrentSavedAmount(goal.id!!)
            goal.toResponseDTO(savedAmount, goalService.computeGoalStatus(goal, savedAmount))
        }
        return ResponseEntity.ok(response)
    }

    @GetMapping("/{id}")
    fun getGoal(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<GoalResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        val goal = goalService.getGoal(org.id!!, id, user)
        val savedAmount = goalService.computeCurrentSavedAmount(goal.id!!)
        return ResponseEntity.ok(goal.toResponseDTO(savedAmount, goalService.computeGoalStatus(goal, savedAmount)))
    }

    @PutMapping("/{id}")
    fun updateGoal(
        @PathVariable id: Long,
        @RequestBody request: UpdateGoalRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<GoalResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        val goal = goalService.updateGoal(org.id!!, id, request.name, request.targetAmount, request.targetDate, user)
        val savedAmount = goalService.computeCurrentSavedAmount(goal.id!!)
        return ResponseEntity.ok(goal.toResponseDTO(savedAmount, goalService.computeGoalStatus(goal, savedAmount)))
    }

    @DeleteMapping("/{id}")
    fun deleteGoal(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        goalService.deleteGoal(org.id!!, id, user)
        return ResponseEntity.noContent().build()
    }

    @PostMapping("/{id}/transactions")
    fun linkTransaction(
        @PathVariable id: Long,
        @Valid @RequestBody request: GoalTransactionRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        goalService.linkTransactionToGoal(org.id!!, id, request.transactionId, user)
        return ResponseEntity.noContent().build()
    }

    @DeleteMapping("/{id}/transactions/{transactionId}")
    fun unlinkTransaction(
        @PathVariable id: Long,
        @PathVariable transactionId: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        goalService.unlinkTransactionFromGoal(org.id!!, id, transactionId, user)
        return ResponseEntity.noContent().build()
    }
}
