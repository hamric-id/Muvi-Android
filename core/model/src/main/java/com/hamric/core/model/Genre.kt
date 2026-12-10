package com.hamric.core.model

data class Genre(
    val id: Int,
    val name: String,
    var posterPath: String? = null
)
