package com.bananaleaf.childcare.trackify.model.dto.transaction

import com.bananaleaf.childcare.trackify.model.entity.Transaction
import org.springframework.data.domain.Page

data class PagedTransactionResponseDTO(
    val content: List<TransactionResponseDTO>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int
)

fun Page<Transaction>.toPagedResponseDTO() = PagedTransactionResponseDTO(
    content = content.map { it.toResponseDTO() },
    page = number,
    size = size,
    totalElements = totalElements,
    totalPages = totalPages
)
