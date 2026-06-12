package com.creditmanagement.web.dto

import org.springframework.data.domain.Page

/** Stable pagination envelope, independent of Spring Data's internal serialization. */
data class PageResponse<T>(
    val content: List<T>,
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
) {
    companion object {
        fun <S, T> from(page: Page<S>, mapper: (S) -> T): PageResponse<T> =
            PageResponse(
                content = page.content.map(mapper),
                page = page.number,
                size = page.size,
                totalElements = page.totalElements,
                totalPages = page.totalPages,
            )
    }
}
