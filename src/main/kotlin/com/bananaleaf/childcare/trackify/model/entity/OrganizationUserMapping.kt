package com.bananaleaf.childcare.trackify.model.entity

import jakarta.persistence.Column
import jakarta.persistence.Embeddable
import jakarta.persistence.Entity
import jakarta.persistence.EnumType
import jakarta.persistence.Enumerated
import jakarta.persistence.FetchType
import jakarta.persistence.Id
import jakarta.persistence.IdClass
import jakarta.persistence.JoinColumn
import jakarta.persistence.ManyToOne
import jakarta.persistence.Table
import java.io.Serializable
import java.sql.Timestamp

@Entity
@Table(name = "organizationusermapping")
@IdClass(OrganizationUserMappingId::class)
class OrganizationUserMapping(

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id", nullable = false)
    var organization: Organization,

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    var user: User,

    // At the moment it is not used we are using roles/permission on user level
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    var role: OrganizationRole = OrganizationRole.MEMBER,

    @Column(name = "joined_at", nullable = false)
    var joinedAt: Timestamp = Timestamp(System.currentTimeMillis())
)

enum class OrganizationRole {
    OWNER, ADMIN, MEMBER
}

@Embeddable
data class OrganizationUserMappingId(
    var organization: Long = 0,
    var user: Long = 0
) : Serializable
