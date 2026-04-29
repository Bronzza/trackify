package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.constants.ErrorMessages
import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.model.entity.Tag
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.TagRepository
import org.springframework.stereotype.Service

@Service
class TagService(
    private val tagRepository: TagRepository,
    private val organizationRepository: OrganizationRepository,
    private val organizationUserMappingRepository: OrganizationUserMappingRepository
) {

    fun createTag(orgId: Long, name: String, currentUser: User): Tag {
        requireMembership(orgId, currentUser)
        if (tagRepository.existsByOrganizationIdAndName(orgId, name)) {
            throw ConflictException("Tag '$name' already exists in this organization")
        }
        val org = organizationRepository.findById(orgId)
            .orElseThrow { NotFoundException(ErrorMessages.ORGANIZATION_NOT_FOUND) }
        return tagRepository.save(Tag(organization = org, name = name, createdBy = currentUser))
    }

    fun listTags(orgId: Long, currentUser: User): List<Tag> {
        requireMembership(orgId, currentUser)
        return tagRepository.findByOrganizationId(orgId)
    }

    fun deleteTag(orgId: Long, tagId: Long, currentUser: User) {
        requireMembership(orgId, currentUser)
        val tag = tagRepository.findByOrganizationIdAndId(orgId, tagId)
            .orElseThrow { NotFoundException("Tag not found in this organization") }
        tagRepository.delete(tag)
    }

    private fun requireMembership(orgId: Long, currentUser: User) {
        if (!organizationUserMappingRepository.existsByOrganizationIdAndUserId(orgId, currentUser.id!!)) {
            throw AuthorizationException(ErrorMessages.ACCESS_DENIED_TO_ORGANIZATION)
        }
    }
}
