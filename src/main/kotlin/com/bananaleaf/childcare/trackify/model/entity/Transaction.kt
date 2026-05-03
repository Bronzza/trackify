package com.bananaleaf.childcare.trackify.model.entity

import com.bananaleaf.childcare.trackify.model.enums.TransactionType
import jakarta.persistence.*
import java.math.BigDecimal
import java.time.LocalDate
import java.time.LocalDateTime

@Entity
@Table(name = "`Transaction`")
class Transaction(
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "transaction_id")
    var id: Long? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "account_id", nullable = false)
    var account: Account,

    @Enumerated(EnumType.STRING)
    @Column(name = "transaction_type", nullable = false)
    var type: TransactionType,

    @Column(name = "amount", precision = 15, scale = 2, nullable = false)
    var amount: BigDecimal,

    @Column(name = "currency_code", length = 3)
    var currency: String? = null,

    @Column(name = "converted_amount", precision = 15, scale = 2)
    var convertedAmount: BigDecimal? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    var category: Category? = null,

    @Column(name = "transfer_id", length = 36)
    var transferId: String? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "organization_id")
    var organization: Organization? = null,

    @Column(name = "idempotency_key")
    var idempotencyKey: String? = null,

    @Column(name = "transaction_date", nullable = false)
    var transactionDate: LocalDate,

    @Column(length = 500)
    var description: String? = null,

    @Column(name = "image_url", length = 1000)
    var imageUrl: String? = null,

    @Column(name = "is_recurring_instance")
    var isRecurringInstance: Boolean = false,

    @Column(name = "recurring_schedule_id")
    var recurringScheduleId: Long? = null,

    @ManyToMany(fetch = FetchType.LAZY)
    @JoinTable(
        name = "TransactionTagMapping",
        joinColumns = [JoinColumn(name = "transaction_id")],
        inverseJoinColumns = [JoinColumn(name = "tag_id")]
    )
    var tags: MutableSet<Tag> = mutableSetOf(),

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "budget_id")
    var budget: Budget? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "goal_id")
    var goal: Goal? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "created_by")
    var createdBy: User? = null,

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "updated_by")
    var updatedBy: User? = null,

    @Column(name = "created_at", updatable = false)
    var createdAt: LocalDateTime? = null,

    @Column(name = "updated_at")
    var updatedAt: LocalDateTime? = null
)
