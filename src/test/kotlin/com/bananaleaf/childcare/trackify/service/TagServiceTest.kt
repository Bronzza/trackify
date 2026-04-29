package com.bananaleaf.childcare.trackify.service

import com.bananaleaf.childcare.trackify.exception.AuthorizationException
import com.bananaleaf.childcare.trackify.exception.ConflictException
import com.bananaleaf.childcare.trackify.exception.NotFoundException
import com.bananaleaf.childcare.trackify.model.entity.Organization
import com.bananaleaf.childcare.trackify.model.entity.Tag
import com.bananaleaf.childcare.trackify.model.entity.User
import com.bananaleaf.childcare.trackify.model.enums.AuthProvider
import com.bananaleaf.childcare.trackify.model.enums.OrganizationType
import com.bananaleaf.childcare.trackify.repository.OrganizationRepository
import com.bananaleaf.childcare.trackify.repository.OrganizationUserMappingRepository
import com.bananaleaf.childcare.trackify.repository.TagRepository
import org.assertj.core.api.Assertions.assertThat
import org.junit.jupiter.api.Test
import org.junit.jupiter.api.assertThrows
import org.junit.jupiter.api.extension.ExtendWith
import org.mockito.InjectMocks
import org.mockito.Mock
import org.mockito.junit.jupiter.MockitoExtension
import org.mockito.kotlin.any
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.util.Optional

@ExtendWith(MockitoExtension::class)
class TagServiceTest {

    @Mock lateinit var tagRepository: TagRepository
    @Mock lateinit var organizationRepository: OrganizationRepository
    @Mock lateinit var organizationUserMappingRepository: OrganizationUserMappingRepository

    @InjectMocks lateinit var tagService: TagService

    private val user = User(id = 1L, email = "user@example.com", passwordHash = "hash",
        displayName = "User", role = "ROLE_USER", authProvider = AuthProvider.EMAIL)
    private val org = Organization(id = 10L, name = "Test Org", type = OrganizationType.SHARED,
        createdBy = user, updatedBy = user)

    private fun stubMember() =
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(10L, 1L)).thenReturn(true)

    private fun stubNotMember() =
        whenever(organizationUserMappingRepository.existsByOrganizationIdAndUserId(10L, 1L)).thenReturn(false)

    // ── createTag ─────────────────────────────────────────────────────────────

    @Test
    fun `createTag_shouldSaveAndReturnTag_whenNameIsUnique`() {
        stubMember()
        whenever(tagRepository.existsByOrganizationIdAndName(10L, "urgent")).thenReturn(false)
        whenever(organizationRepository.findById(10L)).thenReturn(Optional.of(org))
        val savedTag = Tag(id = 1L, organization = org, name = "urgent", createdBy = user)
        whenever(tagRepository.save(any<Tag>())).thenReturn(savedTag)

        val result = tagService.createTag(10L, "urgent", user)

        assertThat(result.name).isEqualTo("urgent")
        verify(tagRepository).save(any<Tag>())
    }

    @Test
    fun `createTag_shouldThrowConflictException_whenNameAlreadyExists`() {
        stubMember()
        whenever(tagRepository.existsByOrganizationIdAndName(10L, "urgent")).thenReturn(true)

        assertThrows<ConflictException> { tagService.createTag(10L, "urgent", user) }
    }

    @Test
    fun `createTag_shouldThrowAuthorizationException_whenUserIsNotMember`() {
        stubNotMember()

        assertThrows<AuthorizationException> { tagService.createTag(10L, "urgent", user) }
    }

    // ── listTags ──────────────────────────────────────────────────────────────

    @Test
    fun `listTags_shouldReturnAllTagsForOrg`() {
        stubMember()
        val tags = listOf(
            Tag(id = 1L, organization = org, name = "urgent", createdBy = user),
            Tag(id = 2L, organization = org, name = "recurring", createdBy = user)
        )
        whenever(tagRepository.findByOrganizationId(10L)).thenReturn(tags)

        val result = tagService.listTags(10L, user)

        assertThat(result).hasSize(2)
        assertThat(result.map { it.name }).containsExactlyInAnyOrder("urgent", "recurring")
    }

    @Test
    fun `listTags_shouldThrowAuthorizationException_whenUserIsNotMember`() {
        stubNotMember()

        assertThrows<AuthorizationException> { tagService.listTags(10L, user) }
    }

    // ── deleteTag ─────────────────────────────────────────────────────────────

    @Test
    fun `deleteTag_shouldDeleteTag_whenFoundInOrg`() {
        stubMember()
        val tag = Tag(id = 5L, organization = org, name = "urgent", createdBy = user)
        whenever(tagRepository.findByOrganizationIdAndId(10L, 5L)).thenReturn(Optional.of(tag))

        tagService.deleteTag(10L, 5L, user)

        verify(tagRepository).delete(tag)
    }

    @Test
    fun `deleteTag_shouldThrowNotFoundException_whenTagNotInOrg`() {
        stubMember()
        whenever(tagRepository.findByOrganizationIdAndId(10L, 99L)).thenReturn(Optional.empty())

        assertThrows<NotFoundException> { tagService.deleteTag(10L, 99L, user) }
    }

    @Test
    fun `deleteTag_shouldThrowAuthorizationException_whenUserIsNotMember`() {
        stubNotMember()

        assertThrows<AuthorizationException> { tagService.deleteTag(10L, 5L, user) }
    }
}
