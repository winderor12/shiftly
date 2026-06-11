package com.example.shiftly.data

import com.squareup.moshi.Json
import com.squareup.moshi.JsonClass

@JsonClass(generateAdapter = true)
data class ShabbatResponse(
    val items: List<ShabbatItem>
)

@JsonClass(generateAdapter = true)
data class ShabbatItem(
    val category: String,
    val date: String,
    val title: String
)
