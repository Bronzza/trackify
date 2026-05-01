package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.model.CustomUserDetails
import com.bananaleaf.childcare.trackify.model.dto.tag.CreateTagRequestDTO
import com.bananaleaf.childcare.trackify.model.dto.tag.TagResponseDTO
import com.bananaleaf.childcare.trackify.model.dto.tag.toResponseDTO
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
    private val organizationContextHolder: OrganizationContextHolder
) {

    @PostMapping
    fun createTag(
        @Valid @RequestBody request: CreateTagRequestDTO,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<TagResponseDTO> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.status(HttpStatus.CREATED).body(tagService.createTag(org.id!!, request.name, user).toResponseDTO())
    }

    @GetMapping
    fun listTags(
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<List<TagResponseDTO>> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        return ResponseEntity.ok(tagService.listTags(org.id!!, user).map { it.toResponseDTO() })
    }

    @DeleteMapping("/{id}")
    fun deleteTag(
        @PathVariable id: Long,
        @AuthenticationPrincipal userDetails: CustomUserDetails,
        httpRequest: HttpServletRequest
    ): ResponseEntity<Void> {
        val user = userDetails.getUser()
        val org = organizationContextHolder.resolve(httpRequest, user)
        tagService.deleteTag(org.id!!, id, user)
        return ResponseEntity.noContent().build()
    }
}
