package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthenticationException
import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.category.CategoryResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.category.CreateCategoryRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.category.UpdateCategoryRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.category.buildCategoryTree
import com.bananaleaf.childcare.trackify.model.dto.category.toResponseDTO
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.CategoryType
import com.bananaleaf.childcare.trackify.repository.UserRepository
import com.bananaleaf.childcare.trackify.service.CategoryService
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
import org.springframework.web.bind.annotation.RequestParam
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/categories")
class CategoryController(
    private val categoryService: CategoryService,
    private val organizationContextHolder: OrganizationContextHolder,
    private val userRepository: UserRepository
) {

    @PostMapping
    fun createCategory(
        @Valid @RequestBody request: CreateCategoryRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<CategoryResponseDTO> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        val category = categoryService.createCategory(
            org.id!!, request.name, request.type, request.parentCategoryId, user
        )
        return ResponseEntity.status(HttpStatus.CREATED).body(category.toResponseDTO())
    }

    @GetMapping
    fun listCategories(
        @RequestParam(required = false) type: CategoryType?,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<List<CategoryResponseDTO>> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        val categories = categoryService.listCategories(org.id!!, type, user)
        return ResponseEntity.ok(buildCategoryTree(categories))
    }

    @GetMapping("/{id}")
    fun getCategoryById(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<CategoryResponseDTO> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        val category = categoryService.getCategoryById(org.id!!, id, user)
        return ResponseEntity.ok(category.toResponseDTO())
    }

    @PutMapping("/{id}")
    fun updateCategory(
        @PathVariable id: Long,
        @RequestBody request: UpdateCategoryRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<CategoryResponseDTO> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        val category = categoryService.updateCategory(
            org.id!!, id, request.name, request.parentCategoryId, user
        )
        return ResponseEntity.ok(category.toResponseDTO())
    }

    @DeleteMapping("/{id}")
    fun deleteCategory(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        categoryService.deleteCategory(org.id!!, id, user)
        return ResponseEntity.noContent().build()
    }

    private fun currentUser(userDetails: CustomUserDetails): User =
        userRepository.findByEmail(userDetails.username)
            .orElseThrow { AuthenticationException(ErrorMessages.AUTHENTICATED_USER_NOT_FOUND) }
}
