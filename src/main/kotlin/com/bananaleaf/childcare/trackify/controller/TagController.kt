package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthenticationException
import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.tag.CreateTagRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.tag.TagResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.tag.toResponseDTO
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.repository.UserRepository
import com.bananaleaf.childcare.trackify.service.OrganizationContextHolder
import com.bananaleaf.childcare.trackify.service.TagService
import jakarta.servlet.http.HttpServletRequest
import jakarta.validation.Valid
import org.springframework.http.HttpStatus
import org.springframework.http.ResponseEntity
import org.springframework.security.core.annotation.AuthenticationPrincipal
import org.springframework.web.bind.annotation.DeleteMapping
import org.springframework.web.bind.annotation.GetMapping
import org.springframework.web.bind.annotation.PathVariable
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/tags")
class TagController(
    private val tagService: TagService,
    private val organizationContextHolder: OrganizationContextHolder,
    private val userRepository: UserRepository
) {

    @PostMapping
    fun createTag(
        @Valid @RequestBody request: CreateTagRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<TagResponseDTO> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        val tag = tagService.createTag(org.id!!, request.name, user)
        return ResponseEntity.status(HttpStatus.CREATED).body(tag.toResponseDTO())
    }

    @GetMapping
    fun listTags(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<List<TagResponseDTO>> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        val tags = tagService.listTags(org.id!!, user).map { it.toResponseDTO() }
        return ResponseEntity.ok(tags)
    }

    @DeleteMapping("/{id}")
    fun deleteTag(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = currentUser(userDetails)
        val org = organizationContextHolder.resolve(httpRequest, user)
        tagService.deleteTag(org.id!!, id, user)
        return ResponseEntity.noContent().build()
    }

    private fun currentUser(userDetails: CustomUserDetails): User =
        userRepository.findByEmail(userDetails.username)
            .orElseThrow { AuthenticationException(ErrorMessages.AUTHENTICATED_USER_NOT_FOUND) }
}
