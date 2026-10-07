package com.victor.mtgcardsearch.common.api

import org.springframework.data.domain.Page

/** JSON shape of a paged response — explicit, instead of serializing Spring Data's PageImpl. */
data class PageResponse<T>(
    val content: List<T>,
    /** Zero-based page number. */
    val page: Int,
    val size: Int,
    val totalElements: Long,
    val totalPages: Int,
) {
    companion object {
        fun <T : Any> from(page: Page<T>) = PageResponse(
            content = page.content,
            page = page.number,
            size = page.size,
            totalElements = page.totalElements,
            totalPages = page.totalPages,
        )
    }
}
