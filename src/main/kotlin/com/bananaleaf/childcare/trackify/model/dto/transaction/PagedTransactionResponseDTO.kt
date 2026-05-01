package com.bananaleaf.childcare.trackify.model.dto.transaction

data class PagedTransactionResponseDTO(
    val content: List<TransactionResponseDTO>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int
)
