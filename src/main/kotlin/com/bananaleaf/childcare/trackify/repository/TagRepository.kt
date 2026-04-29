package com.bananaleaf.childcare.trackify.repository

import com.bananaleaf.childcare.trackify.model.entity.Tag
import org.springframework.data.jpa.repository.JpaRepository
import java.util.Optional

interface TagRepository : JpaRepository<Tag, Long> {
    fun findByOrganizationId(orgId: Long): List<Tag>
    fun findByOrganizationIdAndId(orgId: Long, id: Long): Optional<Tag>
    fun existsByOrganizationIdAndName(orgId: Long, name: String): Boolean
}
