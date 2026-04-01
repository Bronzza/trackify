package com.bananaleaf.childcare.trackify.controller

import com.bananaleaf.childcare.trackify.model.dto.OrganizationUserDTO
import com.bananaleaf.childcare.trackify.service.OrganizationService
import org.springframework.http.ResponseEntity
import org.springframework.web.bind.annotation.PostMapping
import org.springframework.web.bind.annotation.RequestBody
import org.springframework.web.bind.annotation.RequestMapping
import org.springframework.web.bind.annotation.RestController

@RestController
@RequestMapping("/api/organizations")
class OrganizationController (
    private val organizationService: OrganizationService

){
    @PostMapping("/addUser")
    fun addUserToOrganization(@RequestBody request: OrganizationUserDTO): ResponseEntity<OrganizationUserDTO> {
        val responseBody = organizationService.addUserToOrganization(request.organizationName, request.userEmail).let {
            OrganizationUserDTO().apply {
                userEmail = it.user.email
                organizationName = it.organization.name
            }
        }
        return ResponseEntity.ok(responseBody)
    }
}