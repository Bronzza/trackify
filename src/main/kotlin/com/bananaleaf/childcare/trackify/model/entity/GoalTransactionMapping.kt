package com.bananaleaf.childcare.trackify.model.entity

import jakarta.persistence.*
import java.io.Serializable

@Entity
@Table(name = "GoalTransactionMapping")
@IdClass(GoalTransactionMappingId::class)
class GoalTransactionMapping(

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "goal_id", nullable = false)
    var goal: Goal,

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", nullable = false)
    var transaction: Transaction
)

@Embeddable
data class GoalTransactionMappingId(
    var goal: Long = 0,
    var transaction: Long = 0
) : Serializable
