package com.bananaleaf.childcare.trackify.model.dto.transaction

import com.bananaleaf.childcare.trackify.model.entity.Transaction

data class TransferResponseDTO(
    val transferId: String,
    val out: TransactionResponseDTO,
    val `in`: TransactionResponseDTO
)

fun Pair<Transaction, Transaction>.toTransferResponseDTO() = TransferResponseDTO(
    transferId = first.transferId!!,
    out = first.toResponseDTO(),
    `in` = second.toResponseDTO()
)
