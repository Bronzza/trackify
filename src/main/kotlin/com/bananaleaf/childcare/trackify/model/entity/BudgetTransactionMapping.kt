package com.bananaleaf.childcare.trackify.model.entity

import jakarta.persistence.*
import java.io.Serializable

@Entity
@Table(name = "BudgetTransactionMapping")
@IdClass(BudgetTransactionMappingId::class)
class BudgetTransactionMapping(

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "budget_id", nullable = false)
    var budget: Budget,

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "transaction_id", nullable = false)
    var transaction: Transaction
)

@Embeddable
data class BudgetTransactionMappingId(
    var budget: Long = 0,
    var transaction: Long = 0
) : Serializable
