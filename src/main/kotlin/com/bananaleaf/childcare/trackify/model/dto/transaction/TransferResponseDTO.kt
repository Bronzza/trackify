package com.bananaleaf.childcare.trackify.model.dto.transaction

data class TransferResponseDTO(
    val transferId: String,
    val out: TransactionResponseDTO,
    val `in`: TransactionResponseDTO
)
