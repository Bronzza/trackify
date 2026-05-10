package com.bananaleaf.childcare.trackify.model.enums

// Separate from TransactionType — reports need an ALL sentinel that the domain enum lacks
enum class ReportTransactionType {
    INCOME,
    EXPENSE,
    ALL
}
