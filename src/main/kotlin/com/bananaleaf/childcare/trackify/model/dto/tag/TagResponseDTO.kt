package com.bananaleaf.childcare.trackify.model.dto.tag

import com.bananaleaf.childcare.trackify.model.entity.Tag

data class TagResponseDTO(val id: Long, val name: String)

fun Tag.toResponseDTO() = TagResponseDTO(id = id!!, name = name)
