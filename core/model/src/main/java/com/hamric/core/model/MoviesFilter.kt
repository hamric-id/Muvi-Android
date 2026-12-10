package com.hamric.core.model


data class MoviesFilter(
    val keyword: String = "",
    val genreFilter: GenreFilter = GenreFilter()
)

enum class GenreFilterLogic(val delimiter: String) {
    OR("|"),
    AND(",")
}

data class GenreFilter(
    val genreIds: Set<Int> = emptySet(),
    val logic: GenreFilterLogic = GenreFilterLogic.OR
) {
    fun toQueryParam(): String {
        val formatted = genreIds
            .asSequence()
            .distinct()
            .joinToString(separator = logic.delimiter)
        return formatted
    }
}

