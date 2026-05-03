package com.bananaleaf.childcare.trackify.model.entity

import jakarta.persistence.*
import java.io.Serializable

@Entity
@Table(name = "BudgetCategoryMapping")
@IdClass(BudgetCategoryMappingId::class)
class BudgetCategoryMapping(

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "budget_id", nullable = false)
    var budget: Budget,

    @Id
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id", nullable = false)
    var category: Category
)

@Embeddable
data class BudgetCategoryMappingId(
    var budget: Long = 0,
    var category: Long = 0
) : Serializable
