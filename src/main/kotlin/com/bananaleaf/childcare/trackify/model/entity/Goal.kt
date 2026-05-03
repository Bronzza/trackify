package com.bananaleaf.childcare.trackify.model.entity

import jakarta.persistence.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

@Entity
@Table(name = "Goal")
class Goal(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "goal_id")
    var id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id", nullable = false)
    var organization: Organization,

    @Column(name = "goal_name", nullable = false, length = 255)
    var name: String,

    @Column(name = "target_amount", precision = 15, scale = 2, nullable = false)
    var targetAmount: BigDecimal,

    @Column(name = "target_date")
    var targetDate: LocalDate? = null,

    @Column(name = "created_at", updatable = false)
    var createdAt: LocalDateTime? = null,

    @Column(name = "updated_at")
    var updatedAt: LocalDateTime? = null
)
